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

import config.FrontendAppConfig
import controllers.actions.*
import controllers.routes
import models.*
import play.api.Logging
import play.api.i18n.{I18nSupport, Lang, MessagesApi}
import play.api.mvc.{Action, AnyContent, Call, MessagesControllerComponents}
import queries.delete.UnsubmittedMonthlyReturnToDeleteQuery
import repositories.SessionRepository
import services.ManageService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.ReturnTypeViewModel
import views.html.IncompleteReturnsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class IncompleteReturnsController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  authorisationGuard: SchemeAuthorisationGuard,
  reconcileFormpRds: FormpRdsReconcileAction,
  sessionRepository: SessionRepository,
  val controllerComponents: MessagesControllerComponents,
  view: IncompleteReturnsView,
  service: ManageService
)(implicit ec: ExecutionContext, appConfig: FrontendAppConfig)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId andThen reconcileFormpRds).async {
      implicit request =>
        implicit val lang: Lang = messagesApi.preferred(request).lang
        service.getUnsubmittedMonthlyReturnRows(request.cisId).map { rows =>
          if (rows.isEmpty) {
            Redirect(controllers.history.routes.NoIncompleteReturnsController.onPageLoad())
          } else {
            Ok(view(rows))
          }
        }
    }

  def onPageLoadForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen authorisationGuard
      .forAuthorisedInstanceId(instanceId) andThen reconcileFormpRds.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val lang: Lang = messagesApi.preferred(request).lang
        service.getUnsubmittedMonthlyReturnRowsForInstance(instanceId).map { rows =>
          if (rows.isEmpty) {
            Redirect(controllers.history.routes.NoIncompleteReturnsController.onPageLoadForInstance(instanceId))
          } else {
            Ok(view(rows))
          }
        }
    }

  def onDeleteRedirect(monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>
      service.checkUnsubmittedMonthlyReturnDeletion(request.userAnswers, monthlyReturnId).flatMap {
        case Deletable(record) =>
          for {
            updatedAnswers <- Future.fromTry(request.userAnswers.set(UnsubmittedMonthlyReturnToDeleteQuery, record))
            _              <- sessionRepository.set(updatedAnswers)
          } yield Redirect(resolveDeleteRoute(record))
        case _                 =>
          logger.error(
            s"[IncompleteReturnsController][onDeleteRedirect] - Record is non-deletable for monthlyReturnId=$monthlyReturnId"
          )
          Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad()))
      }
    }

  def onDeleteRedirectForInstance(instanceId: String, monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen authorisationGuard.forAuthorisedInstanceId(instanceId))
      .async { implicit request =>
        service.checkUnsubmittedMonthlyReturnDeletion(instanceId, monthlyReturnId).flatMap {
          case Deletable(record) =>
            Future.successful(Redirect(resolveScopedDeleteRoute(instanceId, record)))
          case _                 =>
            logger.error(
              s"[IncompleteReturnsController][onDeleteRedirectForInstance] - Record is non-deletable for monthlyReturnId=$monthlyReturnId"
            )
            Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId))))
        }
      }

  def onContinueRedirect(monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      service.checkUnsubmittedMonthlyReturnDeletion(request.userAnswers, monthlyReturnId).flatMap {
        case Deletable(record) if record.status == viewmodels.StatusViewModel.InProgress =>
          val url =
            if (appConfig.multiTabEnabled) {
              appConfig.continueReturnJourneyMultiTabUrl(
                request.cisId,
                record.taxYear.toString,
                record.taxMonth.toString
              )
            } else {
              appConfig.continueReturnJourneyUrl(
                request.cisId,
                record.taxYear.toString,
                record.taxMonth.toString
              )
            }
          Future.successful(Redirect(url))
        case _                                                                           =>
          logger.warn(s"[IncompleteReturnsController] Record is non-editable for monthlyReturnId=$monthlyReturnId")
          Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad()))
      }
    }

  def onContinueRedirectForInstance(instanceId: String, monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen authorisationGuard.forAuthorisedInstanceId(instanceId))
      .async { implicit request =>
        service.checkUnsubmittedMonthlyReturnDeletion(instanceId, monthlyReturnId).flatMap {
          case Deletable(record) if record.status == viewmodels.StatusViewModel.InProgress =>
            continueReturnUrl(instanceId, record)
          case _                                                                           =>
            logger
              .warn(
                s"[IncompleteReturnsController] Record is non-editable for monthlyReturnId=$monthlyReturnId"
              )
            Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId))))
        }
      }

  private def continueReturnUrl(instanceId: String, record: UnsubmittedMonthlyReturnsRow)(implicit
    hc: uk.gov.hmrc.http.HeaderCarrier
  ): Future[play.api.mvc.Result] =
    if (record.amendment.contains("Y")) {
      service.getSubmittedMonthlyReturns(instanceId).map { submitted =>
        val isOriginalNilReturn = submitted.monthlyReturns
          .find(_.supersededBy.contains(record.monthlyReturnId))
          .exists(_.nilReturnIndicator.equalsIgnoreCase("Nil"))
        val url                 =
          if (appConfig.multiTabEnabled) {
            appConfig.continueAmendReturnJourneyMultiTabUrl(
              instanceId,
              record.taxYear.toString,
              record.taxMonth.toString,
              isOriginalNilReturn
            )
          } else {
            appConfig.continueAmendReturnJourneyUrl(
              instanceId,
              record.taxYear.toString,
              record.taxMonth.toString,
              isOriginalNilReturn
            )
          }
        Redirect(url)
      }
    } else {
      val url =
        if (appConfig.multiTabEnabled) {
          appConfig.continueReturnJourneyMultiTabUrl(instanceId, record.taxYear.toString, record.taxMonth.toString)
        } else {
          appConfig.continueReturnJourneyUrl(instanceId, record.taxYear.toString, record.taxMonth.toString)
        }
      Future.successful(Redirect(url))
    }

  private def resolveDeleteRoute(record: UnsubmittedMonthlyReturnsRow): Call =
    (record.returnType, record.amendment) match {
      case (ReturnTypeViewModel.Nil, Some("Y"))      =>
        controllers.delete.routes.DeleteAmendedNilMonthlyReturnController.onPageLoad()
      case (ReturnTypeViewModel.Nil, Some("N"))      =>
        controllers.delete.routes.DeleteNilMonthlyReturnController.onPageLoad()
      case (ReturnTypeViewModel.Standard, Some("Y")) =>
        controllers.delete.routes.DeleteAmendedMonthlyReturnController.onPageLoad()
      case (ReturnTypeViewModel.Standard, Some("N")) =>
        controllers.delete.routes.DeleteMonthlyReturnController.onPageLoad()
      case _                                         =>
        logger.error(
          s"[IncompleteReturnsController] No delete route mapping for monthlyReturnId=${record.monthlyReturnId}"
        )
        controllers.routes.JourneyRecoveryController.onPageLoad()
    }

  private def resolveScopedDeleteRoute(instanceId: String, record: UnsubmittedMonthlyReturnsRow): Call =
    (record.returnType, record.amendment) match {
      case (ReturnTypeViewModel.Nil, Some("Y"))      =>
        controllers.delete.routes.DeleteAmendedNilMonthlyReturnController
          .onPageLoadForInstance(instanceId, record.monthlyReturnId)
      case (ReturnTypeViewModel.Nil, Some("N"))      =>
        controllers.delete.routes.DeleteNilMonthlyReturnController
          .onPageLoadForInstance(instanceId, record.monthlyReturnId)
      case (ReturnTypeViewModel.Standard, Some("Y")) =>
        controllers.delete.routes.DeleteAmendedMonthlyReturnController
          .onPageLoadForInstance(instanceId, record.monthlyReturnId)
      case (ReturnTypeViewModel.Standard, Some("N")) =>
        controllers.delete.routes.DeleteMonthlyReturnController
          .onPageLoadForInstance(instanceId, record.monthlyReturnId)
      case _                                         =>
        logger.error(
          s"[IncompleteReturnsController] No scoped delete route mapping for monthlyReturnId=${record.monthlyReturnId}"
        )
        controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId))
    }
}
