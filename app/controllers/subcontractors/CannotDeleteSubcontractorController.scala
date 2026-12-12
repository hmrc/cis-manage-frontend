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
import models.NormalMode
import pages.subcontractors.*
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.subcontractors.CannotDeleteSubcontractorView

import javax.inject.Inject

class CannotDeleteSubcontractorController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  val controllerComponents: MessagesControllerComponents,
  view: CannotDeleteSubcontractorView
) extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId) { implicit request =>
      request.userAnswers
        .get(DeleteSubcontractorJourneyPage)
        .fold {
          logger.error(
            "[CannotDeleteSubcontractorController][onPageLoad] - DeleteSubcontractorJourneyPage missing from userAnswers"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        } { journeyData =>
          if (journeyData.subcontractorCanBeDeleted) {
            logger.error(
              "[CannotDeleteSubcontractorController][onPageLoad] - subcontractor is deletable but cannot-delete page reached"
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          } else {

            val subcontractorsPageUrl =
              controllers.subcontractors.routes.SubcontractorsListController
                .onPageLoad(
                  instanceId = request.cisId,
                  mode = NormalMode
                )
                .url

            Ok(
              view(
                subcontractorName = journeyData.subcontractorName,
                subcontractorsPageUrl = subcontractorsPageUrl
              )
            )
          }
        }
    }

  def onPageLoadForInstance(instanceId: String, subbieResourceRef: Long): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>
      request.userAnswers
        .get(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef))
        .filter(_.subbieResourceRef == subbieResourceRef)
        .fold {
          logger.error(
            s"[CannotDeleteSubcontractorController][onPageLoadForInstance] - " +
              s"Missing or invalid delete journey data " +
              s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
          )

          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
        } { journeyData =>
          if (journeyData.subcontractorCanBeDeleted) {
            logger.error(
              "[CannotDeleteSubcontractorController][onPageLoadForInstance] - " +
                "subcontractor is deletable but cannot-delete page reached"
            )

            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
          } else {

            val subcontractorsPageUrl =
              if (request.userAnswers.get(SubcontractorListPage(instanceId)).isDefined) {
                routes.SubcontractorsListController.onPageLoadForInstance(instanceId, NormalMode).url
              } else {
                routes.GetSubcontractorListController.onPageLoadForInstance(instanceId).url
              }

            Ok(
              view(
                subcontractorName = journeyData.subcontractorName,
                subcontractorsPageUrl = subcontractorsPageUrl
              )
            )
          }
        }
    }
}
