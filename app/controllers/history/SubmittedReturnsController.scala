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
import models.history.SubmittedReturnsData
import models.requests.CisIdDataRequest
import pages.history.SubmittedReturnsDataPage
import play.api.Logging
import play.api.i18n.{I18nSupport, Lang, MessagesApi}
import play.api.mvc.{Action, AnyContent, Call, MessagesControllerComponents, Request, Result}
import services.{ManageService, SubmittedReturnsService}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import views.html.history.SubmittedReturnsView
import views.html.monthlyreturns.SubmissionSuccessView
import viewmodels.SubmittedReturnsPageViewModel

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class SubmittedReturnsController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  val controllerComponents: MessagesControllerComponents,
  view: SubmittedReturnsView,
  submittedReturnsService: SubmittedReturnsService,
  manageService: ManageService,
  confirmationView: SubmissionSuccessView,
  appConfig: FrontendAppConfig
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoadSingleYear(taxYear: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      implicit val lang: Lang = messagesApi.preferred(request).lang

      resolveSubmittedReturnsData
        .map { data =>
          submittedReturnsResult(
            submittedReturnsService.buildSingleYearViewModel(data, taxYear, request.cisId),
            controllers.history.routes.NoReturnsSubmittedController.onPageLoad()
          )
        }
        .recover { case ex =>
          logger.error(
            s"[SubmittedReturnsController][onPageLoadSingleYear] - failed to load submitted returns for taxYear=$taxYear",
            ex
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }

  def onPageLoadAllYears: Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      implicit val lang: Lang = messagesApi.preferred(request).lang

      resolveSubmittedReturnsData
        .map { data =>
          submittedReturnsResult(
            submittedReturnsService.buildAllYearsViewModel(data, request.cisId),
            controllers.history.routes.NoReturnsSubmittedController.onPageLoad()
          )
        }
        .recover { case ex =>
          logger.error("[SubmittedReturnsController][onPageLoadAllYears] - failed to load submitted returns", ex)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }

  def onPageLoadSingleYearForInstance(instanceId: String, taxYear: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val lang: Lang = messagesApi.preferred(request).lang

        manageService
          .getSubmittedMonthlyReturns(instanceId)
          .map { data =>
            val viewModel =
              submittedReturnsService.buildSingleYearViewModel(data, taxYear, instanceId, Some(instanceId))
            submittedReturnsResult(
              viewModel,
              controllers.history.routes.NoReturnsSubmittedController.onPageLoadForInstance(instanceId)
            )
          }
          .recover { case ex =>
            logger.error(
              s"[SubmittedReturnsController][onPageLoadSingleYearForInstance] - failed to load submitted returns for taxYear=$taxYear",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }

  def onPageLoadAllYearsForInstance(instanceId: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val lang: Lang = messagesApi.preferred(request).lang

        manageService
          .getSubmittedMonthlyReturns(instanceId)
          .map { data =>
            val viewModel =
              submittedReturnsService.buildAllYearsViewModel(data, instanceId, Some(instanceId))
            submittedReturnsResult(
              viewModel,
              controllers.history.routes.NoReturnsSubmittedController.onPageLoadForInstance(instanceId)
            )
          }
          .recover { case ex =>
            logger.error(
              "[SubmittedReturnsController][onPageLoadAllYearsForInstance] - failed to load submitted returns",
              ex
            )
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }

  private def submittedReturnsResult(
    viewModel: Option[SubmittedReturnsPageViewModel],
    noReturnsRoute: Call
  )(implicit request: Request[AnyContent]): Result =
    viewModel match {
      case Some(vm) if vm.taxYears.isEmpty =>
        Redirect(noReturnsRoute)
      case Some(vm)                        =>
        Ok(view(vm))
      case None                            =>
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
    }

  private def resolveSubmittedReturnsData(implicit
    request: CisIdDataRequest[AnyContent],
    hc: HeaderCarrier
  ): Future[SubmittedReturnsData] =
    request.userAnswers.get(SubmittedReturnsDataPage) match {
      case Some(data) =>
        Future.successful(data)
      case None       =>
        manageService.getSubmittedMonthlyReturns(request.cisId)
    }

  def viewSubmissionReceipt(taxYear: Int, taxMonth: Int, amendment: String): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      implicit val lang: Lang        = messagesApi.preferred(request).lang
      implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
      renderSubmissionReceipt(request.cisId, taxYear, taxMonth, amendment, "viewSubmissionReceipt")
    }

  def viewSubmissionReceiptForInstance(
    instanceId: String,
    taxYear: Int,
    taxMonth: Int,
    amendment: String
  ): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val lang: Lang        = messagesApi.preferred(request).lang
        implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
        renderSubmissionReceipt(instanceId, taxYear, taxMonth, amendment, "viewSubmissionReceiptForInstance")
    }

  private def renderSubmissionReceipt(
    instanceId: String,
    taxYear: Int,
    taxMonth: Int,
    amendment: String,
    actionName: String
  )(implicit lang: Lang, hc: HeaderCarrier, request: Request[AnyContent]): Future[Result] =
    submittedReturnsService
      .getMonthlyReturnComplete(instanceId, taxYear, taxMonth, amendment)
      .map {
        case Right(vm)    => Ok(confirmationView(vm))
        case Left(reason) =>
          logger.warn(s"[$actionName] guard failed: $reason")
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
      .recover { case ex =>
        logger.error(s"[$actionName] failed", ex)
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }

  def startAmendment(taxYear: Int, taxMonth: Int): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
      resolveSubmittedReturnsData
        .flatMap { data =>
          createAmendmentHandoff(data, request.cisId, taxYear, taxMonth, "startAmendment")
        }
        .recover { case ex =>
          logger.error("[startAmendment] failed", ex)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }

  def startAmendmentForInstance(instanceId: String, taxYear: Int, taxMonth: Int): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
        manageService
          .getSubmittedMonthlyReturns(instanceId)
          .flatMap { data =>
            createAmendmentHandoff(data, instanceId, taxYear, taxMonth, "startAmendmentForInstance")
          }
          .recover { case ex =>
            logger.error("[startAmendmentForInstance] failed", ex)
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }

  private def createAmendmentHandoff(
    data: SubmittedReturnsData,
    instanceId: String,
    taxYear: Int,
    taxMonth: Int,
    actionName: String
  )(implicit hc: HeaderCarrier): Future[Result] =
    submittedReturnsService
      .createAmendmentHandoff(data, instanceId, taxYear, taxMonth)
      .map {
        case Right(handoffId) =>
          Redirect(
            if appConfig.multiTabEnabled then appConfig.confirmAmendmentMultiTabUrl(handoffId)
            else appConfig.confirmAmendmentUrl(handoffId)
          )
        case Left(reason)     =>
          logger.warn(s"[$actionName] start amendment failed: $reason")
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }

  def onInProgressRedirect(monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
      redirectInProgressReturn(request.cisId, monthlyReturnId, "onInProgressRedirect")
    }

  def onInProgressRedirectForInstance(instanceId: String, monthlyReturnId: Long): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async {
      implicit request =>
        implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
        redirectInProgressReturn(instanceId, monthlyReturnId, "onInProgressRedirectForInstance")
    }

  private def redirectInProgressReturn(
    instanceId: String,
    monthlyReturnId: Long,
    actionName: String
  )(implicit hc: HeaderCarrier): Future[Result] =
    manageService
      .getSubmittedMonthlyReturns(instanceId)
      .map { response =>
        response.monthlyReturns.find(_.monthlyReturnId == monthlyReturnId) match {
          case Some(data) if data.amendmentStatus.exists(Set("STARTED", "VALIDATED")) =>
            Redirect("#") // TODO
          case Some(data)                                                             =>
            logger.error(
              s"[SubmittedReturnsController][$actionName] - unexpected amendment status=${data.amendmentStatus
                  .getOrElse("missing")} for monthlyReturnId=$monthlyReturnId"
            )
            Redirect(routes.JourneyRecoveryController.onPageLoad())
          case None                                                                   =>
            logger.error(
              s"[SubmittedReturnsController][$actionName] - no in-progress return found for monthlyReturnId=$monthlyReturnId"
            )
            Redirect(routes.JourneyRecoveryController.onPageLoad())
        }
      }
      .recover { case ex =>
        logger.error(s"[SubmittedReturnsController][$actionName] Failed to get submitted monthly returns", ex)
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
}
