/*
 * Copyright 2025 HM Revenue & Customs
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

package controllers

import config.FrontendAppConfig
import play.api.mvc.{Action, AnyContent}
import views.html.SubcontractorsLandingPageView

import javax.inject.Inject

class SubcontractorsLandingPageController @Inject() (
  val controllerComponents: CisControllerComponents,
  view: SubcontractorsLandingPageView
)(implicit appConfig: FrontendAppConfig)
    extends CisController {

  def onPageLoad(instanceId: String): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>

      val cisAccountUrl =
        if (!request.isAgent) {
          appConfig.constructionIndustryOrgAccountUrl
        } else {
          s"${appConfig.constructionIndustryAgentAccountUrl}$instanceId"
        }

      val viewSubcontractorsUrl =
        if (appConfig.multiTabEnabled) {
          controllers.subcontractors.routes.GetSubcontractorListController.onPageLoadForInstance(instanceId).url
        } else {
          controllers.subcontractors.routes.GetSubcontractorListController.onPageLoad().url
        }

      val verificationHistoryUrl =
        if appConfig.multiTabEnabled then
          controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoadForInstance(instanceId).url
        else controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoad().url

      val verifySubcontractorsUrl =
        appConfig.cisVerifySubcontractorUrlFor(instanceId)

      val checkVerificationResultsUrl =
        appConfig.cisCheckVerificationResultsUrlFor(instanceId)

      Ok(
        view(
          cisAccountUrl,
          viewSubcontractorsUrl,
          verificationHistoryUrl,
          appConfig.addSubcontractorUrl(instanceId),
          verifySubcontractorsUrl,
          checkVerificationResultsUrl
        )
      )
    }
}
