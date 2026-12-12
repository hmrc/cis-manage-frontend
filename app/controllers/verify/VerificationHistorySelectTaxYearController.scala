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
import forms.verify.TaxYearFormProvider
import models.verify.VerificationTaxYearSelection
import models.verify.VerificationTaxYearSelection.TaxYear
import play.api.Logging
import play.api.mvc.{Action, AnyContent}
import services.{VerificationHistoryService, VerificationService}
import views.html.verify.{NoVerificationHistoryView, VerificationHistorySelectTaxYearView}

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class VerificationHistorySelectTaxYearController @Inject() (
  val controllerComponents: CisControllerComponents,
  formProvider: TaxYearFormProvider,
  verificationService: VerificationService,
  verificationHistoryService: VerificationHistoryService,
  view: VerificationHistorySelectTaxYearView,
  noHistoryView: NoVerificationHistoryView
)(implicit ec: ExecutionContext)
    extends CisController
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      loadPage(request.cisId, useInstanceRoutes = false)
    }

  def onPageLoadForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        loadPage(instanceId, useInstanceRoutes = true)
    }

  def onSubmit(): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      submitSelection(request.cisId, useInstanceRoutes = false)
    }

  def onSubmitForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        submitSelection(instanceId, useInstanceRoutes = true)
    }

  private def loadPage(instanceId: String, useInstanceRoutes: Boolean)(implicit
    request: play.api.mvc.Request[AnyContent]
  ) =
    verificationService
      .refreshSubmittedVerifications(instanceId)
      .map { history =>
        val taxYears = verificationHistoryService.getSubmittedVerificationTaxYears(history)

        if taxYears.length > 1 then
          Ok(view(formProvider(taxYears), taxYears, Option.when(useInstanceRoutes)(instanceId)))
        else
          taxYears.headOption match
            case Some(year) =>
              val selection   = TaxYear(year.startYear).toPath
              val destination =
                if useInstanceRoutes then
                  routes.VerificationHistoryController.onPageLoadForInstance(selection, instanceId)
                else routes.VerificationHistoryController.onPageLoad(selection)
              Redirect(destination)
            case None       =>
              Ok(noHistoryView(instanceId))
      }
      .recover { ex =>
        logger.error(
          s"[VerificationHistorySelectTaxYearController][loadPage] - failed to retrieve submitted verifications instanceId=$instanceId",
          ex
        )
        Redirect(
          controllers.routes.JourneyRecoveryController.onPageLoad(
            instanceId = Option.when(useInstanceRoutes)(instanceId)
          )
        )
      }

  private def submitSelection(instanceId: String, useInstanceRoutes: Boolean)(implicit
    request: play.api.mvc.Request[AnyContent]
  ) =
    verificationService
      .getSubmittedVerifications(instanceId)
      .map { history =>
        val years = verificationHistoryService.getSubmittedVerificationTaxYears(history)
        val form  = formProvider(years)

        form
          .bindFromRequest()
          .fold(
            formWithErrors => BadRequest(view(formWithErrors, years, Option.when(useInstanceRoutes)(instanceId))),
            selection =>
              Redirect(
                if useInstanceRoutes then
                  routes.VerificationHistoryController.onPageLoadForInstance(selection.toPath, instanceId)
                else routes.VerificationHistoryController.onPageLoad(selection.toPath)
              )
          )
      }
      .recover { ex =>
        logger.error(
          s"[VerificationHistorySelectTaxYearController][submitSelection] - failed to retrieve submitted verifications instanceId=$instanceId",
          ex
        )
        Redirect(
          controllers.routes.JourneyRecoveryController.onPageLoad(
            instanceId = Option.when(useInstanceRoutes)(instanceId)
          )
        )
      }
}
