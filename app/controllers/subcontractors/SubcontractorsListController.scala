/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.subcontractors

import config.FrontendAppConfig
import controllers.actions.*
import forms.subcontractors.SubcontractorsListFormProvider
import models.response.GetSubcontractor
import models.{Mode, UserAnswers}
import pages.CisIdPage
import pages.subcontractors.SubcontractorListPage
import play.api.data.Form
import play.api.i18n.{I18nSupport, Lang, MessagesApi}
import play.api.Logging
import utils.DateTimeFormats
import play.api.mvc.*
import services.PaginationSubcontractorsListService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.ReverificationRules
import viewmodels.subcontractors.*
import views.html.subcontractors.SubcontractorsListView

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.format.DateTimeFormatter
import java.time.{Clock, LocalDate}
import java.util.Locale
import javax.inject.Inject
import scala.util.Try

class SubcontractorsListController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  formProvider: SubcontractorsListFormProvider,
  paginationService: PaginationSubcontractorsListService,
  clock: Clock,
  val controllerComponents: MessagesControllerComponents,
  view: SubcontractorsListView,
  config: FrontendAppConfig
) extends FrontendBaseController
    with I18nSupport
    with Logging {

  val form: Form[String] = formProvider()

  private val SortByName      = "name"
  private val SortByDateAdded = "dateAdded"

  private val SortOrderAsc  = "ascending"
  private val SortOrderDesc = "descending"

  private val StandardJourneyType = "standard"

  private def isNoNameProvided(
    displayName: String
  )(implicit request: RequestHeader): Boolean = {
    val noNameProvided =
      messagesApi.preferred(request)("subcontractorsList.noNameProvided")

    displayName.trim.equalsIgnoreCase(noNameProvided)
  }

  private final case class ListFilters(
    searchTerm: String,
    verificationStatus: VerificationStatusFilter,
    taxTreatment: TaxTreatmentFilter,
    sortBy: String,
    sortOrder: String
  )

  private def encode(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.toString)

  private def normalisedSortBy(value: Option[String]): String =
    value match {
      case Some(SortByDateAdded) => SortByDateAdded
      case Some(SortByName)      => SortByName
      case _                     => SortByName
    }

  private def normalisedSortOrder(value: Option[String]): String =
    value match {
      case Some(SortOrderDesc) => SortOrderDesc
      case Some(SortOrderAsc)  => SortOrderAsc
      case _                   => SortOrderAsc
    }

  private val dateFormatters: Seq[DateTimeFormatter] =
    Seq(
      DateTimeFormatter.ISO_LOCAL_DATE,
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("cy")),
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("cy")),
      DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ENGLISH)
    )

  private def parseDateAdded(value: String): LocalDate =
    dateFormatters.view
      .flatMap(formatter => Try(LocalDate.parse(value.trim, formatter)).toOption)
      .headOption
      .getOrElse(LocalDate.MIN)

  private def listIsForThisClient(userAnswers: UserAnswers, instanceId: String): Boolean =
    userAnswers.get(SubcontractorListPage).isDefined && userAnswers.get(CisIdPage).forall(_ == instanceId)

  private def retrieveList(instanceId: String): Result =
    Redirect(routes.GetSubcontractorListController.onPageLoadForInstance(instanceId))

  private def rowsFromUserAnswers(
    userAnswers: UserAnswers,
    instanceId: String,
    useScopedRoutes: Boolean
  )(implicit lang: Lang): Option[Seq[SubcontractorsListRow]] = {

    val subcontractors =
      if useScopedRoutes then userAnswers.get(SubcontractorListPage(instanceId))
      else userAnswers.get(SubcontractorListPage)

    subcontractors.map(
      _.subcontractors.map(subcontractor => toListRow(subcontractor, instanceId, useScopedRoutes))
    )
  }

  private def listPageCall(
    instanceId: String,
    mode: Mode,
    useScopedRoutes: Boolean,
    page: Int = 1
  ): Call =
    if useScopedRoutes then routes.SubcontractorsListController.onPageLoadForInstance(instanceId, mode, page)
    else routes.SubcontractorsListController.onPageLoad(instanceId, mode, page)

  private def toListRow(
    subcontractor: GetSubcontractor,
    instanceId: String,
    useScopedRoutes: Boolean
  )(implicit lang: Lang): SubcontractorsListRow = {

    val subbieResourceRef = getSubbieResourceRef(subcontractor)

    val reverifyRequired =
      ReverificationRules.reverifyRequired(
        subcontractor,
        LocalDate.now(clock)
      )

    val verificationNumber =
      if (reverifyRequired) {
        ""
      } else {
        subcontractor.verificationNumber
          .filter(_.nonEmpty)
          .getOrElse("")
      }

    val taxTreatment =
      if (reverifyRequired) {
        TaxTreatment.Unknown
      } else {
        toTaxTreatment(subcontractor.taxTreatment)
      }

    SubcontractorsListRow(
      id = subcontractor.subcontractorId.toString,
      name = subcontractor.displayName.getOrElse(""),
      utr = subcontractor.utr.getOrElse(""),
      verified = subcontractor.isVerified && !reverifyRequired,
      verificationNumber = verificationNumber,
      taxTreatment = taxTreatment,
      dateAdded = subcontractor.createDate
        .map(_.format(DateTimeFormats.shortDateFormat()))
        .getOrElse(""),
      subbieResourceRef = subbieResourceRef,
      amendUrl = if (useScopedRoutes) {
        s"${config.cisTypeOfSubcontractorUrl}/amend/multi-tab/start/$subbieResourceRef/$StandardJourneyType?cisId=${encode(instanceId)}"
      } else {
        s"${config.cisTypeOfSubcontractorUrl}/amend/start/$subbieResourceRef/$StandardJourneyType"
      }
    )
  }

  private def getSubbieResourceRef(
    subcontractor: GetSubcontractor
  ): Long =
    subcontractor.subbieResourceRef.getOrElse {
      throw new IllegalStateException(
        s"Missing subbieResourceRef for subcontractorId ${subcontractor.subcontractorId}"
      )
    }

  private def toTaxTreatment(
    taxTreatment: Option[String]
  ): TaxTreatment =
    taxTreatment.map(_.trim.toLowerCase) match {
      case Some("gross") =>
        TaxTreatment.Gross

      case Some("net") =>
        TaxTreatment.StandardRate

      case Some("unmatched") =>
        TaxTreatment.HigherRate

      case _ =>
        TaxTreatment.Unknown
    }

  private def filterRows(
    allRows: Seq[SubcontractorsListRow],
    filters: ListFilters
  )(implicit request: RequestHeader): Seq[SubcontractorsListRow] = {
    val searchFiltered =
      filterBySearchTerm(allRows, filters.searchTerm)

    val verificationFiltered =
      filterByVerificationStatus(searchFiltered, filters.verificationStatus)

    val taxTreatmentFiltered =
      filterByTaxTreatment(verificationFiltered, filters.taxTreatment)

    sortRows(
      taxTreatmentFiltered,
      filters.sortBy,
      filters.sortOrder
    )
  }

  private def filterBySearchTerm(
    rows: Seq[SubcontractorsListRow],
    searchTerm: String
  ): Seq[SubcontractorsListRow] = {
    val trimmedSearchTerm =
      searchTerm.trim

    if (trimmedSearchTerm.isEmpty) {
      rows
    } else {
      val lowerCaseSearchTerm =
        trimmedSearchTerm.toLowerCase(Locale.ENGLISH)

      rows.filter { row =>
        row.name.toLowerCase(Locale.ENGLISH).contains(lowerCaseSearchTerm) ||
        row.utr.contains(trimmedSearchTerm) ||
        row.verificationNumber.contains(trimmedSearchTerm)
      }
    }
  }

  private def filterByVerificationStatus(
    rows: Seq[SubcontractorsListRow],
    verificationStatus: VerificationStatusFilter
  ): Seq[SubcontractorsListRow] =
    verificationStatus match {
      case VerificationStatusFilter.Verified =>
        rows.filter(_.verified)

      case VerificationStatusFilter.NotVerified =>
        rows.filterNot(_.verified)

      case VerificationStatusFilter.All =>
        rows
    }

  private def filterByTaxTreatment(
    rows: Seq[SubcontractorsListRow],
    taxTreatment: TaxTreatmentFilter
  ): Seq[SubcontractorsListRow] =
    taxTreatment match {
      case TaxTreatmentFilter.Gross =>
        rows.filter(_.taxTreatment == TaxTreatment.Gross)

      case TaxTreatmentFilter.HigherRate =>
        rows.filter(_.taxTreatment == TaxTreatment.HigherRate)

      case TaxTreatmentFilter.StandardRate =>
        rows.filter(_.taxTreatment == TaxTreatment.StandardRate)

      case TaxTreatmentFilter.Unknown =>
        rows.filter(_.taxTreatment == TaxTreatment.Unknown)

      case TaxTreatmentFilter.All =>
        rows
    }

  private def sortRows(
    rows: Seq[SubcontractorsListRow],
    sortBy: String,
    sortOrder: String
  )(implicit request: RequestHeader): Seq[SubcontractorsListRow] =
    sortBy match {
      case SortByDateAdded =>
        val sortedRows =
          rows.sortBy(row => parseDateAdded(row.dateAdded))

        if (sortOrder == SortOrderDesc) {
          sortedRows.reverse
        } else {
          sortedRows
        }

      case SortByName =>
        val noNameRows =
          rows.filter(row => isNoNameProvided(row.name))

        val namedRows =
          rows.filterNot(row => isNoNameProvided(row.name))

        val sortedNamedRows =
          namedRows.sortBy(row => row.name.trim.toLowerCase(Locale.ENGLISH))

        val orderedNamedRows =
          if (sortOrder == SortOrderDesc) {
            sortedNamedRows.reverse
          } else {
            sortedNamedRows
          }

        noNameRows ++ orderedNamedRows

      case _ =>
        rows
    }

  private def getListFilters(
    request: RequestHeader
  ): ListFilters =
    ListFilters(
      searchTerm = request.getQueryString("searchTerm").getOrElse("").trim,
      verificationStatus = VerificationStatusFilter.fromString(
        request
          .getQueryString("verificationStatus")
          .getOrElse(VerificationStatusFilter.All.value)
      ),
      taxTreatment = TaxTreatmentFilter.fromString(
        request
          .getQueryString("taxTreatment")
          .getOrElse(TaxTreatmentFilter.All.value)
      ),
      sortBy = normalisedSortBy(request.getQueryString("sortBy")),
      sortOrder = normalisedSortOrder(request.getQueryString("sortOrder"))
    )

  private def getFormFilters(
    formData: Map[String, Seq[String]]
  ): ListFilters =
    ListFilters(
      searchTerm = formData
        .get("searchTerm")
        .flatMap(_.headOption)
        .getOrElse("")
        .trim,
      verificationStatus = VerificationStatusFilter.fromString(
        formData
          .get("verificationStatus")
          .flatMap(_.headOption)
          .getOrElse(VerificationStatusFilter.All.value)
      ),
      taxTreatment = TaxTreatmentFilter.fromString(
        formData
          .get("taxTreatment")
          .flatMap(_.headOption)
          .getOrElse(TaxTreatmentFilter.All.value)
      ),
      sortBy = normalisedSortBy(
        formData
          .get("sortBy")
          .flatMap(_.headOption)
      ),
      sortOrder = normalisedSortOrder(
        formData
          .get("sortOrder")
          .flatMap(_.headOption)
      )
    )

  private def getTargetPage(
    formData: Map[String, Seq[String]]
  ): Int =
    formData
      .get("gotoPage")
      .flatMap(_.headOption)
      .flatMap(_.toIntOption)
      .getOrElse(1)

  private def queryString(
    filters: ListFilters
  ): String =
    Seq(
      Option(filters.searchTerm)
        .filter(_.nonEmpty)
        .map(value => s"searchTerm=${encode(value)}"),
      Option(filters.verificationStatus.value)
        .filter(_ != VerificationStatusFilter.All.value)
        .map(value => s"verificationStatus=${encode(value)}"),
      Option(filters.taxTreatment.value)
        .filter(_ != TaxTreatmentFilter.All.value)
        .map(value => s"taxTreatment=${encode(value)}"),
      Some(s"sortBy=${encode(filters.sortBy)}"),
      Some(s"sortOrder=${encode(filters.sortOrder)}")
    ).flatten.mkString("&")

  private def paginateRows(
    allRows: Seq[SubcontractorsListRow],
    instanceId: String,
    mode: Mode,
    page: Int,
    filters: ListFilters,
    useScopedRoutes: Boolean
  )(implicit request: RequestHeader) =
    paginationService.paginate(
      allItems = filterRows(allRows, filters),
      currentPage = page,
      recordsPerPage = SubcontractorsListConstants.RecordsPerPage,
      baseUrl = listPageCall(instanceId, mode, useScopedRoutes).url,
      queryString = queryString(filters)
    )

  private def renderList(
    formToDisplay: Form[String],
    allRows: Seq[SubcontractorsListRow],
    instanceId: String,
    mode: Mode,
    page: Int,
    filters: ListFilters,
    useScopedRoutes: Boolean
  )(implicit request: Request[AnyContent]) = {
    val result =
      paginateRows(
        allRows,
        instanceId,
        mode,
        page,
        filters,
        useScopedRoutes
      )

    view(
      formToDisplay,
      mode,
      result.items,
      result.pagination,
      result.currentPage,
      result.totalPages,
      result.startIndex,
      result.totalCount,
      instanceId,
      filters.searchTerm,
      filters.verificationStatus.value,
      filters.taxTreatment.value,
      filters.sortBy,
      filters.sortOrder,
      useScopedRoutes
    )
  }

  private def renderPage(
    allRows: Seq[SubcontractorsListRow],
    instanceId: String,
    mode: Mode,
    page: Int,
    filters: ListFilters,
    useScopedRoutes: Boolean
  )(implicit request: Request[AnyContent]): Result =
    Ok(
      renderList(
        form.fill(filters.searchTerm),
        allRows,
        instanceId,
        mode,
        page,
        filters,
        useScopedRoutes
      )
    )

  private def renderInvalidForm(
    formWithErrors: Form[String],
    allRows: Seq[SubcontractorsListRow],
    instanceId: String,
    mode: Mode,
    page: Int,
    filters: ListFilters,
    useScopedRoutes: Boolean
  )(implicit request: Request[AnyContent]): Result = {
    val filtersForResults =
      if (formWithErrors.error("searchTerm").isDefined) {
        filters.copy(searchTerm = "")
      } else {
        filters
      }

    BadRequest(
      renderList(
        formWithErrors,
        allRows,
        instanceId,
        mode,
        page,
        filtersForResults,
        useScopedRoutes
      )
    )
  }

  private def redirectToFilteredList(
    instanceId: String,
    mode: Mode,
    targetPage: Int,
    searchTerm: String,
    filters: ListFilters,
    useScopedRoutes: Boolean
  ): Result = {
    val baseUrl =
      listPageCall(instanceId, mode, useScopedRoutes, targetPage).url

    val filtersForRedirect =
      filters.copy(searchTerm = searchTerm.trim)

    val qs =
      queryString(filtersForRedirect)

    val separator = if (baseUrl.contains("?")) "&" else "?"

    Redirect(
      if (qs.isEmpty) baseUrl else s"$baseUrl$separator$qs"
    )
  }

  def onPageLoad(
    instanceId: String,
    mode: Mode,
    page: Int = 1
  ): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>
      implicit val lang: Lang = messagesApi.preferred(request).lang

      if (!listIsForThisClient(request.userAnswers, instanceId)) {
        retrieveList(instanceId)
      } else {
        rowsFromUserAnswers(request.userAnswers, instanceId, useScopedRoutes = false) match {
          case Some(allRows) if allRows.nonEmpty =>
            renderPage(
              allRows,
              instanceId,
              mode,
              page,
              getListFilters(request),
              useScopedRoutes = false
            )

          case _ =>
            Redirect(routes.NoSubcontractorsExistController.onPageLoad())
        }
      }
    }

  def onSubmit(
    instanceId: String,
    mode: Mode,
    page: Int = 1
  ): Action[AnyContent] =
    (identify andThen getData andThen requireData) { implicit request =>
      implicit val lang: Lang = messagesApi.preferred(request).lang
      if (!listIsForThisClient(request.userAnswers, instanceId)) {
        retrieveList(instanceId)
      } else {
        rowsFromUserAnswers(request.userAnswers, instanceId, useScopedRoutes = false) match {
          case Some(allRows) =>
            val formData =
              request.body.asFormUrlEncoded.getOrElse(Map.empty)

            val filters =
              getFormFilters(formData)

            form
              .bindFromRequest()(request)
              .fold(
                formWithErrors =>
                  renderInvalidForm(
                    formWithErrors,
                    allRows,
                    instanceId,
                    mode,
                    page,
                    filters,
                    useScopedRoutes = false
                  ),
                searchTerm =>
                  redirectToFilteredList(
                    instanceId,
                    mode,
                    getTargetPage(formData),
                    searchTerm,
                    filters,
                    useScopedRoutes = false
                  )
              )

          case None =>
            retrieveList(instanceId)
        }
      }
    }

  def onPageLoadForInstance(
    instanceId: String,
    mode: Mode,
    page: Int = 1
  ): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>

      implicit val lang: Lang = messagesApi.preferred(request).lang

      rowsFromUserAnswers(request.userAnswers, instanceId, useScopedRoutes = true) match {
        case Some(allRows) if allRows.nonEmpty =>
          renderPage(
            allRows,
            instanceId,
            mode,
            page,
            getListFilters(request),
            useScopedRoutes = true
          )

        case Some(_) =>
          Redirect(routes.NoSubcontractorsExistController.onPageLoadForInstance(instanceId))

        case None =>
          logger.error(
            s"[SubcontractorsListController][onPageLoadForInstance] - SubcontractorListPage missing from userAnswers for instanceId $instanceId"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
      }
    }

  def onSubmitForInstance(
    instanceId: String,
    mode: Mode,
    page: Int = 1
  ): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>

      implicit val lang: Lang = messagesApi.preferred(request).lang

      rowsFromUserAnswers(request.userAnswers, instanceId, useScopedRoutes = true) match {
        case Some(allRows) if allRows.nonEmpty =>
          val formData =
            request.body.asFormUrlEncoded.getOrElse(Map.empty)

          val filters =
            getFormFilters(formData)

          form
            .bindFromRequest()(request)
            .fold(
              formWithErrors =>
                renderInvalidForm(
                  formWithErrors,
                  allRows,
                  instanceId,
                  mode,
                  page,
                  filters,
                  useScopedRoutes = true
                ),
              searchTerm =>
                redirectToFilteredList(
                  instanceId,
                  mode,
                  getTargetPage(formData),
                  searchTerm,
                  filters,
                  useScopedRoutes = true
                )
            )

        case Some(_) =>
          Redirect(routes.NoSubcontractorsExistController.onPageLoadForInstance(instanceId))

        case None =>
          logger.error(
            s"[SubcontractorsListController][onSubmitForInstance] - SubcontractorListPage missing from userAnswers for instanceId $instanceId"
          )
          Redirect(
            controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId))
          )
      }
    }
}
