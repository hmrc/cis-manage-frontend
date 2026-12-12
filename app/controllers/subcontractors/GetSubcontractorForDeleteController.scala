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

import controllers.actions.*
import models.requests.DataRequest
import models.subcontractors.DeleteSubcontractorJourneyData
import pages.CisIdPage
import pages.subcontractors.DeleteSubcontractorJourneyPage
import pages.QuestionPage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.SubcontractorService
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success}

class GetSubcontractorForDeleteController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  subcontractorService: SubcontractorService,
  sessionRepository: SessionRepository,
  val controllerComponents: MessagesControllerComponents
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(
    subbieResourceRef: Long
  ): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>
      request.userAnswers.get(CisIdPage) match {

        case Some(instanceId) =>
          subcontractorService
            .getSubcontractorDeleteStatus(instanceId, subbieResourceRef)
            .flatMap { response =>
              saveJourneyData(
                displayName = response.subcontractorName,
                subbieResourceRef = subbieResourceRef,
                canBeDeleted = response.subcontractorCanBeDeleted
              ).map { _ =>
                redirectToNextPage(subbieResourceRef, response.subcontractorCanBeDeleted)
              }
            }
            .recover {
              case UpstreamErrorResponse(_, NOT_FOUND, _, _) =>
                logger.warn(
                  s"[GetSubcontractorForDeleteController] Subcontractor not found " +
                    s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
                )

                Redirect(routes.GetSubcontractorListController.onPageLoad())

              case ex =>
                logger.error(
                  s"[GetSubcontractorForDeleteController] Failed to get delete status " +
                    s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)",
                  ex
                )

                journeyRecoveryRedirect()
            }

        case None =>
          logger.error(
            "[GetSubcontractorForDeleteController] Missing CisId in UserAnswers"
          )

          Future.successful(journeyRecoveryRedirect())
      }
    }

  def onPageLoadForInstance(instanceId: String, subbieResourceRef: Long): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async { implicit request =>
      subcontractorService
        .getSubcontractorDeleteStatus(instanceId, subbieResourceRef)
        .flatMap { response =>
          saveJourneyData(
            displayName = response.subcontractorName,
            subbieResourceRef = subbieResourceRef,
            canBeDeleted = response.subcontractorCanBeDeleted,
            journeyPage = DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef)
          ).map { _ =>
            if (response.subcontractorCanBeDeleted) {
              Redirect(routes.DeleteSubcontractorYesNoController.onPageLoadForInstance(instanceId, subbieResourceRef))
            } else {
              Redirect(routes.CannotDeleteSubcontractorController.onPageLoadForInstance(instanceId, subbieResourceRef))
            }
          }
        }
        .recover {
          case UpstreamErrorResponse(_, NOT_FOUND, _, _) =>
            logger.warn(
              s"[GetSubcontractorForDeleteController] Subcontractor not found " +
                s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
            )
            Redirect(routes.GetSubcontractorListController.onPageLoadForInstance(instanceId))

          case ex =>
            logger.error(
              s"[GetSubcontractorForDeleteController] Failed to get delete status " +
                s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)",
              ex
            )
            journeyRecoveryRedirect(Some(instanceId))
        }
    }

  private def saveJourneyData(
    displayName: String,
    subbieResourceRef: Long,
    canBeDeleted: Boolean,
    journeyPage: QuestionPage[DeleteSubcontractorJourneyData] = DeleteSubcontractorJourneyPage
  )(implicit request: DataRequest[_]): Future[Unit] = {

    val journeyData =
      DeleteSubcontractorJourneyData(
        subcontractorName = displayName,
        subbieResourceRef = subbieResourceRef,
        subcontractorCanBeDeleted = canBeDeleted
      )

    request.userAnswers
      .set(journeyPage, journeyData) match {

      case Success(updatedAnswers) =>
        sessionRepository
          .set(updatedAnswers)
          .map(_ => ())

      case Failure(ex) =>
        logger.error(
          "[GetSubcontractorForDeleteController] Failed to save delete journey data",
          ex
        )

        Future.failed(ex)
    }
  }

  private def redirectToNextPage(
    subbieResourceRef: Long,
    canDelete: Boolean
  ) =
    if (canDelete) {
      Redirect(routes.DeleteSubcontractorYesNoController.onPageLoad(subbieResourceRef))
    } else {
      Redirect(routes.CannotDeleteSubcontractorController.onPageLoad())
    }

  private def journeyRecoveryRedirect(instanceId: Option[String] = None) =
    Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = instanceId))
}
