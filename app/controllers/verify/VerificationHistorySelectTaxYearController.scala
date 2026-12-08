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
      verificationService
        .refreshSubmittedVerifications(request.cisId)
        .map { history =>
          val taxYears = verificationHistoryService.getSubmittedVerificationTaxYears(history)

          if taxYears.length > 1 then Ok(view(formProvider(taxYears), taxYears))
          else
            taxYears.headOption match
              case Some(year) =>
                Redirect(
                  routes.VerificationHistoryController.onPageLoad(
                    TaxYear(year.startYear).toPath
                  )
                )
              case None       =>
                Ok(noHistoryView(request.cisId))
        }
        .recover { ex =>
          logger.error(
            "[VerificationHistorySelectTaxYearController][onPageLoad] - failed to retrieve submitted verifications",
            ex
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }

  def onSubmit(): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      verificationService
        .getSubmittedVerifications(request.cisId)
        .map { history =>
          val years = verificationHistoryService.getSubmittedVerificationTaxYears(history)
          val form  = formProvider(years)

          form
            .bindFromRequest()
            .fold(
              formWithErrors => BadRequest(view(formWithErrors, years)),
              selection => Redirect(routes.VerificationHistoryController.onPageLoad(selection.toPath))
            )
        }
        .recover(_ => Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
    }

  def onPageLoadForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        verificationService
          .refreshSubmittedVerifications(instanceId)
          .map { history =>
            val taxYears = verificationHistoryService.getSubmittedVerificationTaxYears(history)

            if taxYears.length > 1 then Ok(view(formProvider(taxYears), taxYears, Some(instanceId)))
            else
              taxYears.headOption match
                case Some(year) =>
                  Redirect(
                    routes.VerificationHistoryController.onPageLoadForInstance(
                      instanceId,
                      TaxYear(year.startYear).toPath
                    )
                  )
                case None       =>
                  Ok(noHistoryView(instanceId))
          }
          .recover { ex =>
            logger.error(
              "[VerificationHistorySelectTaxYearController][onPageLoadForInstance] - failed to retrieve submitted verifications",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }

  def onSubmitForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        verificationService
          .getSubmittedVerifications(instanceId)
          .map { history =>
            val years = verificationHistoryService.getSubmittedVerificationTaxYears(history)
            val form  = formProvider(years)

            form
              .bindFromRequest()
              .fold(
                formWithErrors => BadRequest(view(formWithErrors, years, Some(instanceId))),
                selection =>
                  Redirect(
                    routes.VerificationHistoryController.onPageLoadForInstance(instanceId, selection.toPath)
                  )
              )
          }
          .recover { ex =>
            logger.error(
              "[VerificationHistorySelectTaxYearController][onSubmitForInstance] - failed to retrieve submitted verifications",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }
}
