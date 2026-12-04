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
import models.verify.VerificationTaxYearSelection
import models.verify.VerificationTaxYearSelection.{AllTaxYears, TaxYear}
import play.api.Logging
import play.api.mvc.{Action, AnyContent}
import services.{VerificationHistoryService, VerificationService}
import views.html.PageNotFoundView
import views.html.verify.{NoVerificationHistoryView, VerificationHistoryView}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class VerificationHistoryController @Inject() (
  val controllerComponents: CisControllerComponents,
  view: VerificationHistoryView,
  noHistoryView: NoVerificationHistoryView,
  notFoundView: PageNotFoundView,
  verificationHistoryService: VerificationHistoryService,
  verificationService: VerificationService
)(implicit ec: ExecutionContext)
    extends CisController
    with Logging {

  def onPageLoad(selectionStr: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      VerificationTaxYearSelection fromPath selectionStr match
        case Some(selection) =>
          verificationService
            .getSubmittedVerifications(request.cisId)
            .map { data =>
              selection match
                case AllTaxYears    =>
                  verificationHistoryService.buildAllYearsViewModel(data, request.cisId) match
                    case Some(vm) if vm.taxYears.nonEmpty => Ok(view(vm))
                    case _                                => Ok(noHistoryView(request.cisId))
                case TaxYear(start) =>
                  verificationHistoryService.buildSingleYearViewModel(data, start, request.cisId) match
                    case Some(vm) if vm.taxYears.nonEmpty => Ok(view(vm))
                    case _                                => NotFound(notFoundView())
            }
            .recover { ex =>
              logger.error(
                "[VerificationHistoryController][onPageLoad] - failed to retrieve submitted verifications",
                ex
              )
              Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
            }
        case None            => Future.successful(NotFound(notFoundView()))
    }

  def onPageLoadForInstance(instanceId: String, selectionStr: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        VerificationTaxYearSelection fromPath selectionStr match
          case Some(selection) =>
            verificationService
              .getSubmittedVerifications(instanceId)
              .map { data =>
                selection match
                  case AllTaxYears    =>
                    verificationHistoryService.buildAllYearsViewModelForInstance(data, instanceId) match
                      case Some(vm) if vm.taxYears.nonEmpty => Ok(view(vm))
                      case _                                => Ok(noHistoryView(instanceId))
                  case TaxYear(start) =>
                    verificationHistoryService.buildSingleYearViewModelForInstance(data, start, instanceId) match {
                      case Some(vm) if vm.taxYears.nonEmpty => Ok(view(vm))
                      case _                                => NotFound(notFoundView())
                    }
              }
              .recover { ex =>
                logger.error(
                  "[VerificationHistoryController][onPageLoadForInstance] - failed to retrieve submitted verifications",
                  ex
                )
                Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
              }
          case None            => Future.successful(NotFound(notFoundView()))
    }
}
