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
import pages.subcontractors.DeletedSubcontractorPage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.subcontractors.SubcontractorDeletedConfirmationView

import javax.inject.Inject

class SubcontractorDeletedConfirmationController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireCisId: CisIdRequiredAction,
  requireData: DataRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  val controllerComponents: MessagesControllerComponents,
  view: SubcontractorDeletedConfirmationView
) extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId) { implicit request =>
      request.userAnswers
        .get(DeletedSubcontractorPage)
        .fold {
          logger.error(
            "[SubcontractorDeletedConfirmationController][onPageLoad] - DeletedSubcontractorPage missing from userAnswers"
          )
          Redirect(
            controllers.routes.JourneyRecoveryController.onPageLoad()
          )
        } { subcontractorName =>

          val url =
            controllers.subcontractors.routes.GetSubcontractorListController
              .onPageLoad()
              .url

          val surveyURL = "#"

          Ok(
            view(
              subcontractorName,
              url,
              surveyURL
            )
          )
        }
    }

  def onPageLoadForInstance(instanceId: String, subbieResourceRef: Long): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>
      request.userAnswers
        .get(DeletedSubcontractorPage(instanceId, subbieResourceRef))
        .fold {
          logger.error(
            s"[SubcontractorDeletedConfirmationController][onPageLoadForInstance] - " +
              s"DeletedSubcontractorPage missing from userAnswers " +
              s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
        } { subcontractorName =>
          val url       = routes.GetSubcontractorListController.onPageLoadForInstance(instanceId).url
          val surveyURL = "#"

          Ok(view(subcontractorName, url, surveyURL))
        }
    }
}
