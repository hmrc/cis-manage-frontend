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
import pages.subcontractors.SubcontractorListPage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import play.api.Logging
import repositories.SessionRepository
import services.SubcontractorService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import models.NormalMode

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success}

class GetSubcontractorListController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  reconcileFormpRds: FormpRdsReconcileAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  sessionRepository: SessionRepository,
  subcontractorService: SubcontractorService,
  val controllerComponents: MessagesControllerComponents
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId andThen reconcileFormpRds).async {
      implicit request =>
        subcontractorService
          .getSubcontractorList(request.cisId)
          .flatMap { response =>
            request.userAnswers.set(SubcontractorListPage, response) match {
              case Success(updatedAnswers) =>
                sessionRepository.set(updatedAnswers).map { _ =>
                  if (response.subcontractors.isEmpty) {
                    Redirect(
                      routes.NoSubcontractorsExistController.onPageLoad()
                    )
                  } else {
                    Redirect(
                      routes.SubcontractorsListController.onPageLoad(
                        request.cisId,
                        NormalMode
                      )
                    )
                  }
                }

              case Failure(e) =>
                logger.error(s"Failed to store subcontractor list in session for cisId ${request.cisId}", e)
                Future.successful(
                  Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
                )
            }
          }
          .recover { case e =>
            logger.error(s"Failed to retrieve subcontractor list for cisId ${request.cisId}", e)
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }

  def onPageLoadForInstance(instanceId: String): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)
      andThen reconcileFormpRds.forInstanceId(instanceId)).async { implicit request =>
      subcontractorService
        .getSubcontractorList(instanceId)
        .flatMap { response =>
          request.userAnswers.set(SubcontractorListPage(instanceId), response) match {
            case Success(updatedAnswers) =>
              sessionRepository.set(updatedAnswers).map { _ =>
                if (response.subcontractors.isEmpty) {
                  Redirect(routes.NoSubcontractorsExistController.onPageLoadForInstance(instanceId))
                } else {
                  Redirect(routes.SubcontractorsListController.onPageLoadForInstance(instanceId, NormalMode))
                }
              }

            case Failure(e) =>
              logger.error(s"Failed to store subcontractor list in session for cisId $instanceId", e)
              Future.successful(
                Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
              )
          }
        }
        .recover { case e =>
          logger.error(s"Failed to retrieve subcontractor list for cisId $instanceId", e)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
        }
    }
}
