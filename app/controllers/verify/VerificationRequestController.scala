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

package controllers.verify

import controllers.{CisController, CisControllerComponents}
import play.api.Logging
import play.api.mvc.{Action, AnyContent}
import services.{VerificationHistoryService, VerificationService}
import views.html.verify.VerificationRequestView

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class VerificationRequestController @Inject() (
  val controllerComponents: CisControllerComponents,
  view: VerificationRequestView,
  verificationHistoryService: VerificationHistoryService,
  verificationService: VerificationService
)(implicit ec: ExecutionContext)
    extends CisController
    with Logging {

  def onPageLoad(verificationBatchId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      load(verificationBatchId, request.cisId)
    }

  def onPageLoadForInstance(verificationBatchId: Long, instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        load(verificationBatchId, instanceId, useInstanceRoutes = true)
    }

  private def load(verificationBatchId: Long, instanceId: String, useInstanceRoutes: Boolean = false)(implicit
    request: play.api.mvc.Request[AnyContent]
  ) =
    verificationService
      .getSubmittedVerifications(instanceId)
      .map { data =>
        verificationHistoryService.buildVerificationRequestViewModel(data, verificationBatchId, instanceId) match {
          case Some(vm) => Ok(view(vm))
          case None     =>
            logger.error(
              s"[VerificationRequestController][load] - batch not found instanceId=$instanceId verificationBatchId=$verificationBatchId"
            )
            Redirect(
              controllers.routes.JourneyRecoveryController.onPageLoad(
                instanceId = Option.when(useInstanceRoutes)(instanceId)
              )
            )
        }
      }
      .recover { case ex =>
        logger.error(
          s"[VerificationRequestController][load] - failed to retrieve verification batch instanceId=$instanceId verificationBatchId=$verificationBatchId",
          ex
        )
        Redirect(
          controllers.routes.JourneyRecoveryController.onPageLoad(
            instanceId = Option.when(useInstanceRoutes)(instanceId)
          )
        )
      }
}
