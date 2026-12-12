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
import forms.subcontractors.DeleteSubcontractorYesNoFormProvider
import models.Mode
import models.audit.DeleteSubcontractorAuditEventModel
import models.requests.*
import pages.subcontractors.{DeleteSubcontractorJourneyPage, DeleteSubcontractorYesNoPage, DeletedSubcontractorPage, SubcontractorListPage}
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.{AuditService, SubcontractorService}
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.subcontractors.DeleteSubcontractorYesNoView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class DeleteSubcontractorYesNoController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  subcontractorService: SubcontractorService,
  auditService: AuditService,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  schemeAuthorisationGuard: SchemeAuthorisationGuard,
  formProvider: DeleteSubcontractorYesNoFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: DeleteSubcontractorYesNoView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  private val form: Form[Boolean] = formProvider()

  def onPageLoad(verificationNumber: Long, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData) { implicit request =>
      request.userAnswers
        .get(DeleteSubcontractorJourneyPage)
        .fold {
          logger.error(
            "[DeleteSubcontractorYesNoController][onPageLoad] - DeleteSubcontractorJourneyPage missing from userAnswers"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        } { journeyData =>
          if (!journeyData.subcontractorCanBeDeleted) {
            Redirect(
              controllers.subcontractors.routes.CannotDeleteSubcontractorController.onPageLoad()
            )
          } else {
            val preparedForm =
              request.userAnswers
                .get(DeleteSubcontractorYesNoPage)
                .fold(form)(form.fill)

            val subcontractorName = request.userAnswers
              .get(SubcontractorListPage)
              .flatMap(_.subcontractors.find(_.subbieResourceRef.contains(verificationNumber)))
              .flatMap(_.displayName)
              .getOrElse(journeyData.subcontractorName)

            Ok(
              view(
                verificationNumber,
                subcontractorName,
                preparedForm,
                mode
              )
            )
          }
        }
    }

  def onSubmit(verificationNumber: Long, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            request.userAnswers
              .get(DeleteSubcontractorJourneyPage)
              .fold(
                Future.successful {
                  logger.error(
                    "[DeleteSubcontractorYesNoController][onSubmit] - DeleteSubcontractorJourneyPage missing on form error"
                  )
                  Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
                }
              ) { journeyData =>
                Future.successful(
                  BadRequest(
                    view(
                      verificationNumber,
                      journeyData.subcontractorName,
                      formWithErrors,
                      mode
                    )
                  )
                )
              },
          value =>
            if (!value) {
              Future.successful(
                Redirect(
                  controllers.subcontractors.routes.SubcontractorsListController.onPageLoad(request.cisId, mode)
                )
              )
            } else {
              request.userAnswers
                .get(DeleteSubcontractorJourneyPage)
                .fold {
                  logger.error(
                    "[DeleteSubcontractorYesNoController][onSubmit] - DeleteSubcontractorJourneyPage missing from userAnswers"
                  )
                  Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
                } { journeyData =>
                  val foundSubcontractor  = request.userAnswers
                    .get(SubcontractorListPage)
                    .flatMap(_.subcontractors.find(_.subbieResourceRef.contains(verificationNumber)))
                  val subcontractorName   = foundSubcontractor
                    .flatMap(_.displayName)
                    .getOrElse(journeyData.subcontractorName)
                  val typeOfSubcontractor = foundSubcontractor.flatMap(_.normalisedType)
                  subcontractorService
                    .deleteSubcontractor(request.cisId, verificationNumber)
                    .flatMap { _ =>
                      auditService.sendEvent(
                        DeleteSubcontractorAuditEventModel(
                          cisId = request.cisId,
                          subcontractorName = subcontractorName,
                          subcontractorResourceRef = verificationNumber,
                          typeOfSubcontractor = typeOfSubcontractor
                        )
                      )
                      cleanupUserAnswers(subcontractorName)
                        .map { _ =>
                          Redirect(
                            controllers.subcontractors.routes.SubcontractorDeletedConfirmationController
                              .onPageLoad()
                          )
                        }
                    }
                    .recover { case ex =>
                      logger.error(
                        s"[DeleteSubcontractorYesNoController] Failed to delete subcontractor " +
                          s"(cisId=${request.cisId}, subbieResourceRef=$verificationNumber)",
                        ex
                      )
                      Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
                    }
                }
            }
        )
    }

  def onPageLoadForInstance(instanceId: String, subbieResourceRef: Long, mode: Mode): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)) { implicit request =>
      request.userAnswers
        .get(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef))
        .filter(_.subbieResourceRef == subbieResourceRef) match {

        case Some(journeyData) if journeyData.subcontractorCanBeDeleted =>
          Ok(
            view(
              subbieResourceRef,
              journeyData.subcontractorName,
              form,
              mode,
              Some(instanceId)
            )
          )

        case Some(_) =>
          Redirect(routes.CannotDeleteSubcontractorController.onPageLoadForInstance(instanceId, subbieResourceRef))

        case None =>
          logger.error(
            s"[DeleteSubcontractorYesNoController][onPageLoadForInstance] " +
              s"Missing or invalid delete journey data " +
              s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
      }
    }

  def onSubmitForInstance(instanceId: String, subbieResourceRef: Long, mode: Mode): Action[AnyContent] =
    (identify
      andThen getData
      andThen requireData
      andThen schemeAuthorisationGuard.forInstanceId(instanceId)).async { implicit request =>
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            request.userAnswers
              .get(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef))
              .filter(_.subbieResourceRef == subbieResourceRef) match {

              case Some(journeyData) if journeyData.subcontractorCanBeDeleted =>
                Future.successful(
                  BadRequest(
                    view(
                      subbieResourceRef,
                      journeyData.subcontractorName,
                      formWithErrors,
                      mode,
                      Some(instanceId)
                    )
                  )
                )

              case Some(_) =>
                Future.successful(
                  Redirect(
                    routes.CannotDeleteSubcontractorController.onPageLoadForInstance(instanceId, subbieResourceRef)
                  )
                )

              case None =>
                Future.successful(
                  Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
                )
            },
          value =>
            if (!value) {
              Future.successful(Redirect(routes.SubcontractorsListController.onPageLoadForInstance(instanceId, mode)))
            } else {
              request.userAnswers
                .get(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef))
                .filter(_.subbieResourceRef == subbieResourceRef) match {

                case Some(journeyData) if journeyData.subcontractorCanBeDeleted =>
                  subcontractorService
                    .getSubcontractorDeleteStatus(instanceId, subbieResourceRef)
                    .flatMap { response =>
                      if (!response.subcontractorCanBeDeleted) {
                        Future.successful(
                          Redirect(
                            routes.GetSubcontractorForDeleteController
                              .onPageLoadForInstance(instanceId, subbieResourceRef)
                          )
                        )
                      } else {
                        val typeOfSubcontractor =
                          request.userAnswers
                            .get(SubcontractorListPage(instanceId))
                            .flatMap(
                              _.subcontractors.find(
                                _.subbieResourceRef.contains(subbieResourceRef)
                              )
                            )
                            .flatMap(_.normalisedType)

                        val subcontractorName =
                          response.subcontractorName

                        subcontractorService
                          .deleteSubcontractor(instanceId, subbieResourceRef)
                          .flatMap { _ =>
                            auditService.sendEvent(
                              DeleteSubcontractorAuditEventModel(
                                cisId = instanceId,
                                subcontractorName = subcontractorName,
                                subcontractorResourceRef = subbieResourceRef,
                                typeOfSubcontractor = typeOfSubcontractor
                              )
                            )

                            cleanupUserAnswersForInstance(
                              instanceId,
                              subbieResourceRef,
                              subcontractorName
                            ).map { _ =>
                              Redirect(
                                routes.SubcontractorDeletedConfirmationController
                                  .onPageLoadForInstance(instanceId, subbieResourceRef)
                              )
                            }.recover { case ex =>
                              logger.error(
                                s"[DeleteSubcontractorYesNoController] " +
                                  s"Subcontractor deleted but session cleanup failed " +
                                  s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)",
                                ex
                              )
                              Redirect(
                                controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId))
                              )
                            }
                          }
                      }
                    }
                    .recover {
                      case UpstreamErrorResponse(_, NOT_FOUND, _, _) =>
                        Redirect(routes.GetSubcontractorListController.onPageLoadForInstance(instanceId))

                      case ex =>
                        logger.error(
                          s"[DeleteSubcontractorYesNoController] " +
                            s"Failed to validate or delete subcontractor " +
                            s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)",
                          ex
                        )
                        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
                    }

                case Some(_) =>
                  Future.successful(
                    Redirect(
                      routes.CannotDeleteSubcontractorController.onPageLoadForInstance(instanceId, subbieResourceRef)
                    )
                  )

                case None =>
                  logger.error(
                    s"[DeleteSubcontractorYesNoController][onSubmitForInstance] " +
                      s"Missing or invalid delete journey data " +
                      s"(instanceId=$instanceId, subbieResourceRef=$subbieResourceRef)"
                  )
                  Future.successful(
                    Redirect(controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(instanceId)))
                  )
              }
            }
        )
    }

  private def cleanupUserAnswers(
    subcontractorName: String
  )(implicit request: CisIdDataRequest[AnyContent]): Future[Boolean] =
    Future
      .fromTry {
        for {
          ua1 <- request.userAnswers.set(DeletedSubcontractorPage, subcontractorName)
          ua2 <- ua1.remove(DeleteSubcontractorJourneyPage)
          ua3 <- ua2.remove(DeleteSubcontractorYesNoPage)
          ua4 <- ua3.remove(SubcontractorListPage)
        } yield ua4
      }
      .flatMap(sessionRepository.set)

  private def cleanupUserAnswersForInstance(
    instanceId: String,
    subbieResourceRef: Long,
    subcontractorName: String
  )(implicit request: DataRequest[AnyContent]): Future[Boolean] =
    Future
      .fromTry {
        for {
          ua1 <- request.userAnswers.set(
                   DeletedSubcontractorPage(instanceId, subbieResourceRef),
                   subcontractorName
                 )

          ua2 <- ua1.remove(
                   DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef)
                 )

          ua3 <- ua2.remove(
                   SubcontractorListPage(instanceId)
                 )
        } yield ua3
      }
      .flatMap(sessionRepository.set)
}
