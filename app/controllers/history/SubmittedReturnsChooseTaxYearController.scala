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

package controllers.history

import controllers.actions.*
import forms.history.SubmittedReturnsChooseTaxYearFormProvider
import models.history.TaxYearSelection.{AllTaxYears, TaxYear}
import models.history.TaxYearSelection
import pages.history.SubmittedReturnsChooseTaxYearPage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.ManageService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.history.SubmittedReturnsChooseTaxYearView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try
import scala.util.matching.Regex

class SubmittedReturnsChooseTaxYearController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  reconcileFormpRds: FormpRdsReconcileAction,
  formProvider: SubmittedReturnsChooseTaxYearFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: SubmittedReturnsChooseTaxYearView,
  manageService: ManageService
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  private val taxYearRegex: Regex = Regex("^(\\d{4})\\sto\\s(\\d{4})$")

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId andThen reconcileFormpRds).async {
      implicit request =>
        manageService
          .getSubmittedTaxYears(request.cisId)
          .map {
            case Nil =>
              Redirect(controllers.history.routes.NoReturnsSubmittedController.onPageLoad())

            case Seq((start, _)) =>
              Redirect(controllers.history.routes.SubmittedReturnsController.onPageLoadSingleYear(start.toString))

            case taxYears =>
              val taxYearStrings = taxYears.map((start, end) => s"$start to $end")
              val form           = formProvider(taxYearStrings)
              val preparedForm   = request.userAnswers.get(SubmittedReturnsChooseTaxYearPage) match {
                case None        => form
                case Some(value) => form.fill(value.toString)
              }
              Ok(view(preparedForm, taxYearStrings))
          }
          .recover { err =>
            logger.error(
              "[SubmittedReturnsChooseTaxYearController][onPageLoad] - Error trying to retrieve submitted tax years",
              err
            )
            Redirect(controllers.routes.SystemErrorController.onPageLoad())
          }
    }

  def onSubmit(): Action[AnyContent] = (identify andThen getData andThen requireData andThen requireCisId).async {
    implicit request =>
      manageService.getSubmittedTaxYears(request.cisId).flatMap { taxYears =>
        val taxYearStrings = taxYears.map((start, end) => s"$start to $end")

        formProvider(taxYearStrings)
          .bindFromRequest()
          .fold(
            formWithErrors => Future.successful(BadRequest(view(formWithErrors, taxYearStrings))),
            value =>
              parseTaxYearSelection(value, "onSubmit").flatMap { selection =>
                for {
                  updatedAnswers <-
                    Future.fromTry(request.userAnswers.set(SubmittedReturnsChooseTaxYearPage, selection))
                  _              <- sessionRepository.set(updatedAnswers)
                } yield selection match {
                  case TaxYear(start, _) =>
                    Redirect(controllers.history.routes.SubmittedReturnsController.onPageLoadSingleYear(start.toString))
                  case AllTaxYears       =>
                    Redirect(controllers.history.routes.SubmittedReturnsController.onPageLoadAllYears())
                }
              }
          )
      }
  }

  def onPageLoadForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard
      .forInstanceId(instanceId) andThen reconcileFormpRds.forInstanceId(instanceId)).async { implicit request =>
      manageService
        .getSubmittedTaxYears(instanceId)
        .map {
          case Nil =>
            Redirect(controllers.history.routes.NoReturnsSubmittedController.onPageLoadForInstance(instanceId))

          case Seq((start, _)) =>
            Redirect(
              controllers.history.routes.SubmittedReturnsController
                .onPageLoadSingleYearForInstance(instanceId, start.toString)
            )

          case taxYears =>
            val taxYearStrings = taxYears.map((start, end) => s"$start to $end")
            Ok(view(formProvider(taxYearStrings), taxYearStrings, Some(instanceId)))
        }
        .recover { err =>
          logger.error(
            "[SubmittedReturnsChooseTaxYearController][onPageLoadForInstance] - Error trying to retrieve submitted tax years",
            err
          )
          Redirect(controllers.routes.SystemErrorController.onPageLoad())
        }
    }

  def onSubmitForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        manageService.getSubmittedTaxYears(instanceId).flatMap { taxYears =>
          val taxYearStrings = taxYears.map((start, end) => s"$start to $end")

          formProvider(taxYearStrings)
            .bindFromRequest()
            .fold(
              formWithErrors => Future.successful(BadRequest(view(formWithErrors, taxYearStrings, Some(instanceId)))),
              value =>
                parseTaxYearSelection(value, "onSubmitForInstance").map {
                  case TaxYear(start, _) =>
                    Redirect(
                      controllers.history.routes.SubmittedReturnsController
                        .onPageLoadSingleYearForInstance(instanceId, start.toString)
                    )
                  case AllTaxYears       =>
                    Redirect(
                      controllers.history.routes.SubmittedReturnsController.onPageLoadAllYearsForInstance(instanceId)
                    )
                }
            )
        }
    }

  private def parseTaxYearSelection(value: String, actionName: String): Future[TaxYearSelection] =
    value match {
      case taxYearRegex(start, end) =>
        Future.fromTry(
          Try(TaxYear(start.toInt, end.toInt)).recover { ex =>
            logger.error(
              s"[SubmittedReturnsChooseTaxYearController][$actionName] - Unable to parse tax year start/end",
              ex
            )
            throw new Exception("Unable to parse tax year start/end")
          }
        )
      case "all"                    => Future.successful(AllTaxYears)
      case _                        => Future.failed(Exception("unable to parse tax year selection"))
    }
}
