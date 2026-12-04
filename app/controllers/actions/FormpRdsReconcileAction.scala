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

package controllers.actions

import models.requests.{CisIdDataRequest, DataRequest}
import pages.{AgentClientsPage, CisIdPage}
import play.api.Logging
import play.api.http.Status.{NOT_FOUND, PRECONDITION_FAILED}
import play.api.mvc.Results.Redirect
import play.api.mvc.{ActionFilter, Result}
import services.PrepopService
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

trait FormpRdsReconcileAction extends ActionFilter[CisIdDataRequest] {
  def forInstanceId(instanceId: String): ActionFilter[DataRequest]
}

// F1 - runs the FORMP vs RDS DataCache comparison/update before a target-link destination is served.
class FormpRdsReconcileActionImpl @Inject() (
  prepopService: PrepopService
)(implicit val executionContext: ExecutionContext)
    extends FormpRdsReconcileAction
    with Logging {

  override protected def filter[A](request: CisIdDataRequest[A]): Future[Option[Result]] =
    reconcile(request, request.userId, request.cisId, resolveTaxOffice(request))

  override def forInstanceId(instanceId: String): ActionFilter[DataRequest] =
    new ActionFilter[DataRequest] {

      override protected def executionContext: ExecutionContext =
        FormpRdsReconcileActionImpl.this.executionContext

      override protected def filter[A](request: DataRequest[A]): Future[Option[Result]] =
        filterForInstanceId(request, instanceId)
    }

  private[actions] def filterForInstanceId[A](
    request: DataRequest[A],
    instanceId: String
  ): Future[Option[Result]] = {
    val taxOffice =
      if (request.isAgent) {
        AgentClientsPage
          .findClient(request.userAnswers, instanceId)
          .map(client => (client.taxOfficeNumber, client.taxOfficeRef))
      } else if (request.userAnswers.get(CisIdPage).contains(instanceId)) {
        request.employerReference.map(ref => (ref.taxOfficeNumber, ref.taxOfficeReference))
      } else {
        None
      }

    reconcile(request, request.userId, instanceId, taxOffice)
  }

  private def reconcile[A](
    request: play.api.mvc.Request[A],
    userId: String,
    instanceId: String,
    taxOffice: Option[(String, String)]
  ): Future[Option[Result]] = {
    implicit val hc: HeaderCarrier =
      HeaderCarrierConverter.fromRequestAndSession(request, request.session)

    taxOffice match {
      case None =>
        logger.warn(
          s"[FormpRdsReconcileAction] Missing tax office details for instanceId=$instanceId; cannot run FORMP-RDS comparison"
        )
        Future.successful(
          Some(
            Redirect(controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad())
              .addingToSession("userId" -> userId)(request)
          )
        )

      case Some((taxOfficeNumber, taxOfficeReference)) =>
        prepopService
          .prepopulateContractorKnownFacts(instanceId, taxOfficeNumber, taxOfficeReference)
          .map(_ => None)
          .recover {
            case u: UpstreamErrorResponse if u.statusCode == PRECONDITION_FAILED || u.statusCode == NOT_FOUND =>
              logger.warn(
                s"[FormpRdsReconcileAction] Contractor data missing for instanceId=$instanceId (status=${u.statusCode})"
              )
              Some(
                Redirect(controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad())
                  .addingToSession("userId" -> userId)(request)
              )

            case NonFatal(e) =>
              logger.error(s"[FormpRdsReconcileAction] FORMP-RDS comparison failed for instanceId=$instanceId", e)
              Some(Redirect(controllers.routes.SystemErrorController.onPageLoad()))
          }
    }
  }

  private def resolveTaxOffice[A](request: CisIdDataRequest[A]): Option[(String, String)] =
    request.employerReference match {
      case Some(ref) => Some((ref.taxOfficeNumber, ref.taxOfficeReference))
      case None      =>
        request.userAnswers
          .get(AgentClientsPage)
          .flatMap(_.find(_.uniqueId == request.cisId))
          .map(client => (client.taxOfficeNumber, client.taxOfficeRef))
    }
}
