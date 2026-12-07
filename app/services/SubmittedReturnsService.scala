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

package services

import config.FrontendAppConfig
import connectors.ConstructionIndustrySchemeConnector
import models.history.*
import models.history.AmendmentHandoffData.given
import models.history.SubmittedReturnsHistorySource.{AllYears, SingleYear}
import models.response.GetSubmittedMonthlyReturnsDataResponse
import play.api.i18n.{Lang, MessagesApi}
import uk.gov.hmrc.http.HeaderCarrier
import viewmodels.*
import utils.{DateTimeFormats, IrMarkReferenceGenerator, Utils}
import viewmodels.StatusViewModel.Text
import play.api.libs.json.Json

import java.time.*
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class SubmittedReturnsService @Inject() (
  connector: ConstructionIndustrySchemeConnector,
  messagesApi: MessagesApi
)(implicit appConfig: FrontendAppConfig, ec: ExecutionContext) {

  private val GMTTimezone: ZoneId            = ZoneId.of("GMT")
  private val amendmentCutOff: LocalDateTime = LocalDateTime.of(2016, 2, 5, 0, 0)

  private def parseAcceptedTime(acceptedTime: String): Option[LocalDateTime] =
    scala.util.Try(LocalDateTime.parse(acceptedTime.take(19))).toOption

  def buildAllYearsViewModel(data: SubmittedReturnsData, instanceId: String)(implicit
    lang: Lang
  ): Option[SubmittedReturnsPageViewModel] =
    buildAllYearsViewModel(data, instanceId, useScopedRoutes = false)

  def buildAllYearsViewModel(
    data: SubmittedReturnsData,
    instanceId: String,
    useScopedRoutes: Boolean
  )(implicit lang: Lang): Option[SubmittedReturnsPageViewModel] = {
    val scopedInstanceId = Option.when(useScopedRoutes)(instanceId)
    val taxYearSections  = buildTaxYearSections(data, AllYears, instanceId, scopedInstanceId)

    Some(
      SubmittedReturnsPageViewModel(
        taxYears = taxYearSections,
        selectedTaxYear = None,
        showReturnToTaxYearsLink = taxYearSections.size > 1,
        instanceId = scopedInstanceId
      )
    )
  }

  def buildSingleYearViewModel(data: SubmittedReturnsData, taxYear: String, instanceId: String)(implicit
    lang: Lang
  ): Option[SubmittedReturnsPageViewModel] =
    buildSingleYearViewModel(data, taxYear, instanceId, useScopedRoutes = false)

  def buildSingleYearViewModel(
    data: SubmittedReturnsData,
    taxYear: String,
    instanceId: String,
    useScopedRoutes: Boolean
  )(implicit lang: Lang): Option[SubmittedReturnsPageViewModel] = {
    val scopedInstanceId = Option.when(useScopedRoutes)(instanceId)
    taxYear.toIntOption.map { taxYearInt =>
      val taxYearSections = buildTaxYearSections(data, SingleYear, instanceId, scopedInstanceId)

      SubmittedReturnsPageViewModel(
        taxYears = taxYearSections.filter(_.fromYear == taxYearInt),
        selectedTaxYear = Some(taxYear),
        showReturnToTaxYearsLink = taxYearSections.size > 1,
        instanceId = scopedInstanceId
      )
    }
  }

  def createAmendmentHandoff(
    data: SubmittedReturnsData,
    instanceId: String,
    taxYear: Int,
    taxMonth: Int
  )(implicit hc: HeaderCarrier): Future[Either[String, String]] = {
    val contractorName   = data.scheme.name
    val monthlyReturnOpt = data.monthlyReturns.find(mr => mr.taxYear == taxYear && mr.taxMonth == taxMonth)

    val submissionOpt = monthlyReturnOpt.flatMap { monthlyReturn =>
      data.submissions.find(_.activeObjectId.contains(monthlyReturn.monthlyReturnId))
    }

    monthlyReturnOpt match {
      case Some(monthlyReturn) =>
        val originalReturnType = if (monthlyReturn.nilReturnIndicator.equalsIgnoreCase("Nil")) {
          "MonthlyNilReturn"
        } else {
          "MonthlyStandardReturn"
        }
        val payload            = AmendmentHandoffData(
          instanceId = instanceId,
          taxYear = taxYear,
          taxMonth = taxMonth,
          contractorName = contractorName,
          originalReturnType = originalReturnType,
          acceptedTime = submissionOpt.flatMap(_.acceptedTime).map(_.toString)
        )

        connector
          .createJourneyHandoff(
            journeyType = "amend-monthly-return",
            data = Json.toJsObject(payload)
          )
          .map(Right(_))

      case None =>
        Future.successful(Left(s"No monthly return found for tax year $taxYear and month $taxMonth"))
    }
  }

  def buildSubmittedReturnPrintViewModel(
    data: GetSubmittedMonthlyReturnsDataResponse,
    lang: Lang
  ): SubmittedReturnPrintViewModel = {
    val langCode = lang.code

    val submittedDateTime = data.submission.flatMap(_.acceptedTime).map(_.atZone(GMTTimezone))

    val submittedTime = submittedDateTime
      .map(_.format(DateTimeFormats.timeFormat()(lang)))
      .getOrElse("")

    val submittedDate = submittedDateTime
      .map(_.format(DateTimeFormats.dateTimeFormat()(lang)))
      .getOrElse("")

    val receiptReferenceNumber =
      data.submission.flatMap(_.hmrcMarkGgis).map(IrMarkReferenceGenerator.fromBase64).getOrElse("")

    val totalPaymentsMade    =
      Utils.formatCurrency(
        data.monthlyReturnItems.flatMap(_.totalPayments).map(_.replace(",", "")).map(BigDecimal(_)).sum
      )
    val totalCostOfMaterials =
      Utils.formatCurrency(
        data.monthlyReturnItems.flatMap(_.costOfMaterials).map(_.replace(",", "")).map(BigDecimal(_)).sum
      )
    val totalTaxDeducted     =
      Utils.formatCurrency(
        data.monthlyReturnItems.flatMap(_.totalDeducted).map(_.replace(",", "")).map(BigDecimal(_)).sum
      )
    val subcontractors       =
      Utils.sortByName(data.monthlyReturnItems.map { item =>
        SubcontractorPayment(
          name = item.subcontractorName.getOrElse(""),
          verificationNumber = item.verificationNumber.getOrElse(""),
          paymentsMade = Utils.formatCurrency(Utils.toBigDecimal(item.totalPayments)),
          costOfMaterials = Utils.formatCurrency(Utils.toBigDecimal(item.costOfMaterials)),
          taxDeducted = Utils.formatCurrency(Utils.toBigDecimal(item.totalDeducted))
        )
      })(_.name)

    SubmittedReturnPrintViewModel(
      monthYear = Utils.monthYear(data.taxYear, data.taxMonth, langCode),
      submittedTime = submittedTime,
      submittedDate = submittedDate,
      receiptReferenceNumber = receiptReferenceNumber,
      submissionType = if (data.nilReturnIndicator == "Y") {
        ReturnTypeViewModel.Nil.toString.toLowerCase
      } else {
        ReturnTypeViewModel.Standard.toString.toLowerCase
      },
      contractorName = data.scheme.name,
      payeReference = s"${data.scheme.taxOfficeNumber}/${data.scheme.taxOfficeReference}",
      totalPaymentsMade = totalPaymentsMade,
      totalCostOfMaterials = totalCostOfMaterials,
      totalTaxDeducted = totalTaxDeducted,
      subcontractors = subcontractors
    )
  }

  private def buildTaxYearSections(
    data: SubmittedReturnsData,
    source: SubmittedReturnsHistorySource,
    instanceId: String,
    scopedInstanceId: Option[String]
  )(implicit lang: Lang): Seq[TaxYearHistoryViewModel] = {
    val rowsWithTaxYear =
      data.monthlyReturns
        .sortBy(mr => (mr.taxYear, mr.taxMonth))(Ordering.Tuple2(Ordering.Int, Ordering.Int).reverse)
        .map { monthlyReturn =>
          val submissionOpt = data.submissions.find(_.activeObjectId.contains(monthlyReturn.monthlyReturnId))
          val fromYear      = taxYearFromYear(monthlyReturn.taxYear, monthlyReturn.taxMonth)
          fromYear -> toRowViewModel(monthlyReturn, submissionOpt, source, instanceId, scopedInstanceId)
        }

    rowsWithTaxYear
      .groupBy(_._1)
      .toSeq
      .sortBy(_._1)(Ordering.Int.reverse)
      .map { case (fromYear, rows) =>
        TaxYearHistoryViewModel(
          fromYear = fromYear,
          toYear = fromYear + 1,
          rows = rows.map(_._2)
        )
      }
  }

  def taxYearFromYear(taxYear: Int, taxMonth: Int): Int =
    val returnPeriodDate = LocalDate.of(taxYear, taxMonth, 5)
    val taxYearStartDate = LocalDate.of(taxYear, 4, 6)

    if (returnPeriodDate.isBefore(taxYearStartDate)) {
      taxYear - 1
    } else {
      taxYear
    }

  private def toRowViewModel(
    monthlyReturn: SubmittedMonthlyReturnData,
    submissionOpt: Option[SubmittedSubmissionData],
    source: SubmittedReturnsHistorySource,
    instanceId: String,
    scopedInstanceId: Option[String]
  )(implicit lang: Lang): SubmittedReturnsRowViewModel = {
    val periodEndText     = buildReturnPeriodEnd(monthlyReturn)
    val returnType        = buildReturnType(monthlyReturn)
    val dateSubmittedText = buildDateSubmittedText(submissionOpt)
    val amendUrl          = buildAmendUrl(monthlyReturn, scopedInstanceId)
    val sourceValue       = source.queryValue
    val monthlyReturnUrl  = scopedInstanceId match {
      case Some(scopedId) =>
        controllers.history.routes.PrintSubmissionDetailsController
          .onPageLoadForInstance(
            scopedId,
            monthlyReturn.taxYear,
            monthlyReturn.taxMonth,
            monthlyReturn.amendment,
            sourceValue
          )
          .url
      case None           =>
        controllers.history.routes.PrintSubmissionDetailsController
          .onPageLoad(monthlyReturn.taxYear, monthlyReturn.taxMonth, monthlyReturn.amendment, sourceValue)
          .url
    }

    SubmittedReturnsRowViewModel(
      returnPeriodEnd = periodEndText,
      returnType = returnType,
      dateSubmitted = dateSubmittedText,
      monthlyReturn = LinkViewModel(
        url = monthlyReturnUrl,
        hiddenText = periodEndText
      ),
      submissionReceipt = buildSubmissionReceipt(
        submissionOpt,
        periodEndText,
        monthlyReturn.taxYear,
        monthlyReturn.taxMonth,
        scopedInstanceId
      ),
      status = buildStatus(monthlyReturn, submissionOpt, amendUrl, instanceId)
    )
  }

  private def buildReturnPeriodEnd(monthlyReturn: SubmittedMonthlyReturnData)(implicit lang: Lang): String =
    YearMonth
      .of(monthlyReturn.taxYear, monthlyReturn.taxMonth)
      .format(DateTimeFormats.monthYearFormat())

  private def buildReturnType(monthlyReturn: SubmittedMonthlyReturnData): ReturnTypeViewModel =
    monthlyReturn.nilReturnIndicator match {
      case ReturnTypeViewModel.Nil.toString      => ReturnTypeViewModel.Nil
      case ReturnTypeViewModel.Standard.toString => ReturnTypeViewModel.Standard
      case _                                     => ReturnTypeViewModel.Unknown
    }

  private def buildDateSubmittedText(submissionOpt: Option[SubmittedSubmissionData])(implicit lang: Lang): String =
    submissionOpt
      .flatMap(_.acceptedTime)
      .map(_.atZone(GMTTimezone).toLocalDate.format(DateTimeFormats.shortDateFormat()))
      .getOrElse("")

  private def buildSubmissionReceipt(
    submissionOpt: Option[SubmittedSubmissionData],
    periodEndText: String,
    taxYear: Int,
    taxMonth: Int,
    scopedInstanceId: Option[String]
  ): StatusViewModel =
    if (isSubmissionReceiptAvailable(submissionOpt)) {

      StatusViewModel.Link(
        link = LinkViewModel(
          url = scopedInstanceId match {
            case Some(instanceId) =>
              controllers.history.routes.SubmittedReturnsController
                .viewSubmissionReceiptForInstance(instanceId, taxYear, taxMonth, "N")
                .url
            case None             =>
              s"/construction-industry-scheme/management/monthly-return/confirmation-history?taxYear=$taxYear&taxMonth=$taxMonth&amendment=N"
          },
          hiddenText = periodEndText
        ),
        textKey = "site.view",
        hiddenTextKey = "history.returnHistory.hidden.submissionReceipt"
      )
    } else {
      Text("")
    }

  private def isSubmissionReceiptAvailable(submissionOpt: Option[SubmittedSubmissionData]): Boolean =
    submissionOpt.exists { submission =>
      val irMarkSent     = submission.hmrcMarkGenerated
      val irMarkReceived = submission.hmrcMarkGgis

      irMarkSent.isDefined &&
      irMarkReceived.isDefined &&
      irMarkSent == irMarkReceived
    }

  private def buildStatus(
    monthlyReturn: SubmittedMonthlyReturnData,
    submissionOpt: Option[SubmittedSubmissionData],
    amendUrl: String,
    instanceId: String
  )(implicit lang: Lang): StatusViewModel = {
    val acceptedTimeOpt = submissionOpt.flatMap(_.acceptedTime).map(_.atZone(GMTTimezone).toLocalDateTime)

    acceptedTimeOpt match {
      case None =>
        StatusViewModel.Text("history.returnHistory.status.notAvailable")

      case Some(acceptedTime) =>
        monthlyReturn.status match {
          case "SUBMITTED" =>
            if (isSuperseded(monthlyReturn)) {
              buildAmendmentStatus(monthlyReturn, amendUrl, instanceId)
            } else if (!acceptedTime.isBefore(amendmentCutOff)) {
              StatusViewModel.Link(
                link = LinkViewModel(
                  url = amendUrl,
                  hiddenText = buildReturnPeriodEnd(monthlyReturn)
                ),
                textKey = "history.returnHistory.status.amend",
                hiddenTextKey = "history.returnHistory.hidden.status.amend"
              )
            } else {
              StatusViewModel.Text("history.returnHistory.status.notAvailable")
            }

          case "SUBMITTED_NO_RECEIPT" =>
            StatusViewModel.AwaitingConfirmation

          case _ =>
            StatusViewModel.Text("")
        }
    }
  }

  private def buildAmendmentStatus(
    monthlyReturn: SubmittedMonthlyReturnData,
    amendUrl: String,
    instanceId: String
  )(implicit lang: Lang): StatusViewModel =
    monthlyReturn.amendmentStatus match {
      case Some("STARTED") | Some("VALIDATED")                               =>
        StatusViewModel.Link(
          link = LinkViewModel(
            url =
              if (appConfig.multiTabEnabled)
                appConfig.continueAmendReturnJourneyMultiTabUrl(
                  instanceId,
                  monthlyReturn.taxYear.toString,
                  monthlyReturn.taxMonth.toString,
                  isOriginalNilReturn = monthlyReturn.nilReturnIndicator.equalsIgnoreCase("Nil")
                )
              else
                appConfig.continueAmendReturnJourneyUrl(
                  instanceId,
                  monthlyReturn.taxYear.toString,
                  monthlyReturn.taxMonth.toString,
                  isOriginalNilReturn = monthlyReturn.nilReturnIndicator.equalsIgnoreCase("Nil")
                ),
            hiddenText = buildReturnPeriodEnd(monthlyReturn)
          ),
          textKey = "history.returnHistory.status.inProgress",
          hiddenTextKey = "history.returnHistory.hidden.status.inProgress"
        )
      case Some("PENDING") | Some("ACCEPTED") | Some("SUBMITTED_NO_RECEIPT") =>
        StatusViewModel.AwaitingConfirmation
      case Some("SUBMITTED")                                                 =>
        StatusViewModel.Link(
          link = LinkViewModel(
            url = amendUrl,
            hiddenText = buildReturnPeriodEnd(monthlyReturn)
          ),
          textKey = "history.returnHistory.status.amend",
          hiddenTextKey = "history.returnHistory.hidden.status.amend"
        )
      case Some("DEPARTMENTAL_ERROR") | Some("FATAL_ERROR")                  =>
        StatusViewModel.Text("history.returnHistory.status.notAvailable")
      case _                                                                 =>
        StatusViewModel.Text("")
    }

  private def buildAmendUrl(
    monthlyReturn: SubmittedMonthlyReturnData,
    scopedInstanceId: Option[String]
  ): String =
    scopedInstanceId match {
      case Some(instanceId) =>
        controllers.history.routes.SubmittedReturnsController
          .startAmendmentForInstance(instanceId, monthlyReturn.taxYear, monthlyReturn.taxMonth)
          .url
      case None             =>
        controllers.history.routes.SubmittedReturnsController
          .startAmendment(
            taxYear = monthlyReturn.taxYear,
            taxMonth = monthlyReturn.taxMonth
          )
          .url
    }

  private def isSuperseded(monthlyReturn: SubmittedMonthlyReturnData): Boolean =
    monthlyReturn.supersededBy.exists(_ > 0)

  def getMonthlyReturnComplete(
    instanceId: String,
    taxYear: Int,
    taxMonth: Int,
    amendment: String
  )(implicit hc: HeaderCarrier, lang: Lang): Future[Either[String, SubmissionReceiptViewModel]] =
    connector.getMonthlyReturnComplete(instanceId, taxYear, taxMonth, amendment).map { response =>
      val submission = response.submission.headOption

      submission match {
        case Some(sub) if !isSubmissionValid(sub, amendment) =>
          Left(s"Submission guard failed: status=${sub.status.getOrElse("None")}, amendment=$amendment")
        case Some(sub) if !hasValidIrMark(sub)               =>
          Left("Submission guard failed: IRMark sent/received is null or does not match")
        case _                                               =>
          Right(buildReceiptViewModel(response, instanceId, taxYear, taxMonth))
      }
    }

  private def isSubmissionValid(sub: models.history.CompleteSubmissionData, amendment: String): Boolean =
    sub.status.contains("SUBMITTED") || amendment.equalsIgnoreCase("Y")

  private def hasValidIrMark(sub: models.history.CompleteSubmissionData): Boolean =
    (sub.hmrcMarkGenerated, sub.hmrcMarkGgis) match {
      case (Some(sent), Some(received)) if sent.nonEmpty && received.nonEmpty => sent == received
      case _                                                                  => false
    }

  private def buildReceiptReturnType(nilIndicator: Option[String]): String =
    nilIndicator match {
      case Some(n) if n.trim.equalsIgnoreCase("Y") => "submissionConfirmation.returnType.nil"
      case _                                       => "submissionConfirmation.returnType.monthly"
    }

  private def buildReceiptViewModel(
    response: MonthlyReturnCompleteResponse,
    instanceId: String,
    taxYear: Int,
    taxMonth: Int
  )(implicit lang: Lang): SubmissionReceiptViewModel = {
    val scheme     = response.scheme.headOption
    val mr         = response.monthlyReturn.headOption
    val submission = response.submission.headOption

    val monthName = Month.of(taxMonth).getDisplayName(TextStyle.FULL, Locale.forLanguageTag(lang.code))

    val returnType = buildReceiptReturnType(mr.flatMap(_.nilReturnIndicator))

    val submissionType = submission.map(_.submissionType).getOrElse("Monthly return")

    val payeReference = scheme
      .map { s =>
        s"${s.taxOfficeNumber}/${s.taxOfficeReference}"
      }
      .getOrElse("")

    val submittedAt = submission
      .flatMap(_.acceptedTime)
      .flatMap(parseAcceptedTime)
      .map { dateTime =>
        val time = dateTime.atZone(GMTTimezone).format(DateTimeFormats.timeFormat()(lang))
        val date = dateTime.toLocalDate.format(DateTimeFormats.dateTimeFormat()(lang))
        messagesApi("submissionConfirmation.submittedOn.value", time, date)(lang)
      }

    val items = Utils.sortByName(response.monthlyReturnItems.map { item =>
      SubcontractorPayment(
        name = item.subcontractorName.getOrElse(""),
        verificationNumber = item.verificationNumber.getOrElse(""),
        paymentsMade = Utils.formatCurrency(Utils.toBigDecimal(item.totalPayments)),
        costOfMaterials = Utils.formatCurrency(Utils.toBigDecimal(item.costOfMaterials)),
        taxDeducted = Utils.formatCurrency(Utils.toBigDecimal(item.totalDeducted))
      )
    })(_.name)

    SubmissionReceiptViewModel(
      contractorName = scheme.flatMap(_.name).getOrElse(""),
      payeReference = payeReference,
      taxYear = taxYear,
      taxMonth = taxMonth,
      returnPeriodEnd = s"$monthName $taxYear",
      returnType = returnType,
      submissionType = submissionType,
      hmrcMark = submission.flatMap(_.hmrcMarkGenerated).map { mark =>
        scala.util.Try(utils.IrMarkReferenceGenerator.fromBase64(mark)).getOrElse(mark)
      },
      submittedAt = submittedAt,
      emailRecipient = submission.flatMap(_.emailRecipient),
      instanceId = instanceId,
      items = items
    )
  }
}
