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

package controllers.delete

import controllers.actions.*
import forms.delete.DeleteAmendedNilMonthlyReturnFormProvider
import models.{Deletable, Mode, UnsubmittedMonthlyReturnsRow}
import pages.CisIdPage
import queries.delete.UnsubmittedMonthlyReturnToDeleteQuery
import repositories.SessionRepository
import pages.delete.DeleteAmendedNilMonthlyReturnPage
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.ManageService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.ReturnTypeViewModel
import views.html.delete.DeleteAmendedNilMonthlyReturnView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

class DeleteAmendedNilMonthlyReturnController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  deletableReturnAction: DeletableReturnAction,
  sessionRepository: SessionRepository,
  authorisationGuard: SchemeAuthorisationGuard,
  service: ManageService,
  formProvider: DeleteAmendedNilMonthlyReturnFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: DeleteAmendedNilMonthlyReturnView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  val form: Form[Boolean] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen deletableReturnAction) { implicit request =>
      request.userAnswers.get(CisIdPage) match {
        case Some(instanceId) =>
          Ok(
            view(
              form,
              request.returnToDelete.monthYear(messagesApi.preferred(request).lang.code),
              mode,
              instanceId,
              request.returnToDelete.monthlyReturnId,
              Some(controllers.delete.routes.DeleteAmendedNilMonthlyReturnController.onSubmit())
            )
          )
        case None             => Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen deletableReturnAction).async { implicit request =>
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            Future.successful(
              request.userAnswers
                .get(CisIdPage)
                .fold[play.api.mvc.Result](
                  Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
                )(instanceId =>
                  BadRequest(
                    view(
                      formWithErrors,
                      request.returnToDelete.monthYear(messagesApi.preferred(request).lang.code),
                      mode,
                      instanceId,
                      request.returnToDelete.monthlyReturnId,
                      Some(controllers.delete.routes.DeleteAmendedNilMonthlyReturnController.onSubmit())
                    )
                  )
                )
            ),
          shouldDelete =>
            service
              .checkUnsubmittedMonthlyReturnDeletion(
                request.userAnswers,
                request.returnToDelete.monthlyReturnId
              )
              .flatMap {
                case Deletable(record) if shouldDelete =>
                  service.deleteUnsubmittedMonthlyReturn(request.userAnswers, record).flatMap { _ =>
                    Future.fromTry(request.userAnswers.remove(UnsubmittedMonthlyReturnToDeleteQuery)).flatMap {
                      answers =>
                        sessionRepository
                          .set(answers)
                          .map(_ =>
                            Redirect(
                              request.userAnswers
                                .get(CisIdPage)
                                .map(controllers.routes.ReturnsLandingController.onPageLoad(_))
                                .getOrElse(controllers.routes.JourneyRecoveryController.onPageLoad())
                            )
                          )
                    }
                  }
                case Deletable(_)                      =>
                  Future.fromTry(request.userAnswers.remove(UnsubmittedMonthlyReturnToDeleteQuery)).flatMap { answers =>
                    sessionRepository
                      .set(answers)
                      .map(_ =>
                        Redirect(
                          request.userAnswers
                            .get(CisIdPage)
                            .map(controllers.routes.ReturnsLandingController.onPageLoad(_))
                            .getOrElse(controllers.routes.JourneyRecoveryController.onPageLoad())
                        )
                      )
                  }
                case _                                 =>
                  Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
              }
              .recover { case NonFatal(ex) =>
                logger.error(
                  s"[DeleteAmendedNilMonthlyReturnController][onSubmit] Failed to process monthlyReturnId=${request.returnToDelete.monthlyReturnId}",
                  ex
                )
                Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
              }
        )
    }

  def onPageLoadForInstance(instanceId: String, monthlyReturnId: Long, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen authorisationGuard.forAuthorisedInstanceId(instanceId))
      .async { implicit request =>
        getDeletableReturn(instanceId, monthlyReturnId)
          .map {
            case Some(record) =>
              val preparedForm = request.userAnswers.get(DeleteAmendedNilMonthlyReturnPage) match {
                case None        => form
                case Some(value) => form.fill(value)
              }
              Ok(
                view(
                  preparedForm,
                  record.monthYear(messagesApi.preferred(request).lang.code),
                  mode,
                  instanceId,
                  monthlyReturnId
                )
              )
            case None         =>
              Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
          .recover { case NonFatal(ex) =>
            logger.error(
              s"[DeleteAmendedNilMonthlyReturnController][onPageLoadForInstance] Failed for monthlyReturnId=$monthlyReturnId",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
      }

  def onSubmitForInstance(instanceId: String, monthlyReturnId: Long, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen authorisationGuard.forAuthorisedInstanceId(instanceId))
      .async { implicit request =>
        getDeletableReturn(instanceId, monthlyReturnId)
          .flatMap {
            case Some(record) =>
              form
                .bindFromRequest()
                .fold(
                  formWithErrors => {
                    val monthYear = record.monthYear(messagesApi.preferred(request).lang.code)
                    Future.successful(
                      BadRequest(view(formWithErrors, monthYear, mode, instanceId, monthlyReturnId))
                    )
                  },
                  shouldDelete =>
                    if (shouldDelete) {
                      service.deleteUnsubmittedMonthlyReturn(instanceId, record).map { _ =>
                        Redirect(controllers.routes.ReturnsLandingController.onPageLoad(instanceId))
                      }
                    } else {
                      Future.successful(Redirect(controllers.routes.ReturnsLandingController.onPageLoad(instanceId)))
                    }
                )
            case None         =>
              Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
          }
          .recover { case NonFatal(ex) =>
            logger.error(
              s"[DeleteAmendedNilMonthlyReturnController][onSubmitForInstance] Failed to process monthlyReturnId=$monthlyReturnId",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
      }

  private def getDeletableReturn(instanceId: String, monthlyReturnId: Long)(implicit
    request: play.api.mvc.Request[AnyContent]
  ): Future[Option[UnsubmittedMonthlyReturnsRow]] =
    service.checkUnsubmittedMonthlyReturnDeletion(instanceId, monthlyReturnId).map {
      case Deletable(record) if record.returnType == ReturnTypeViewModel.Nil && record.amendment.contains("Y") =>
        Some(record)
      case Deletable(_)                                                                                        =>
        logger.warn(
          s"[DeleteAmendedNilMonthlyReturnController] Wrong return type for monthlyReturnId=$monthlyReturnId"
        )
        None
      case _                                                                                                   =>
        logger.warn(
          s"[DeleteAmendedNilMonthlyReturnController] Record is not deletable for monthlyReturnId=$monthlyReturnId"
        )
        None
    }
}
