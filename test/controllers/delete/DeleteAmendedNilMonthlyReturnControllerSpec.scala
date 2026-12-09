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

package controllers.delete

import base.SpecBase
import controllers.actions.{FakeSchemeAuthorisationGuard, SchemeAuthorisationGuard}
import controllers.routes
import forms.delete.DeleteAmendedNilMonthlyReturnFormProvider
import models.{Deletable, NotDeletable, UnsubmittedMonthlyReturnsRow}
import models.requests.DataRequest
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{never, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import play.api.inject.bind
import play.api.mvc.{ActionFilter, Result}
import play.api.mvc.Results.Redirect
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import pages.CisIdPage
import services.ManageService
import uk.gov.hmrc.http.HeaderCarrier
import viewmodels.{ReturnTypeViewModel, StatusViewModel}
import views.html.delete.DeleteAmendedNilMonthlyReturnView

import scala.concurrent.{ExecutionContext, Future}

class DeleteAmendedNilMonthlyReturnControllerSpec extends SpecBase with MockitoSugar {

  private val instanceId      = "1"
  private val monthlyReturnId = 3000L
  private val monthYear       = "April 2026"
  private val form            = new DeleteAmendedNilMonthlyReturnFormProvider()()
  private val deletableRow    =
    UnsubmittedMonthlyReturnsRow(
      2026,
      4,
      ReturnTypeViewModel.Nil,
      StatusViewModel.InProgress,
      monthlyReturnId,
      None,
      Some("Y"),
      true
    )

  private lazy val routeUrl: String =
    controllers.delete.routes.DeleteAmendedNilMonthlyReturnController
      .onPageLoadForInstance(instanceId, monthlyReturnId)
      .url

  private def stubDeletableReturn(service: ManageService): Unit =
    when(
      service.checkUnsubmittedMonthlyReturnDeletion(any[String], any[Long])(any[HeaderCarrier])
    ).thenReturn(Future.successful(Deletable(deletableRow)))

  "DeleteAmendedNilMonthlyReturn Controller" - {

    "must render the return specified by the instance and monthly return ids" in {
      val service = mock[ManageService]
      stubDeletableReturn(service)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(bind[ManageService].toInstance(service))
          .build()

      running(application) {
        val request = FakeRequest(GET, routeUrl)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[DeleteAmendedNilMonthlyReturnView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, monthYear, models.NormalMode, instanceId, monthlyReturnId)(
          request,
          messages(application)
        ).toString
        verify(service).checkUnsubmittedMonthlyReturnDeletion(eqTo(instanceId), eqTo(monthlyReturnId))(
          any[HeaderCarrier]
        )
      }
    }

    "must delete the URL-selected return without relying on session return-selection state" in {
      val service = mock[ManageService]
      stubDeletableReturn(service)
      when(service.deleteUnsubmittedMonthlyReturn(any[String], any[UnsubmittedMonthlyReturnsRow])(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(bind[ManageService].toInstance(service))
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routeUrl)
            .withFormUrlEncodedBody(("value", "true"))
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.ReturnsLandingController.onPageLoad(instanceId).url
        verify(service).deleteUnsubmittedMonthlyReturn(eqTo(instanceId), eqTo(deletableRow))(any[HeaderCarrier])
      }
    }

    "must redirect to the returns landing page when deletion is declined" in {
      val service = mock[ManageService]
      stubDeletableReturn(service)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(bind[ManageService].toInstance(service))
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routeUrl)
            .withFormUrlEncodedBody(("value", "false"))
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.ReturnsLandingController.onPageLoad(instanceId).url
        verify(service, never())
          .deleteUnsubmittedMonthlyReturn(any[String], any[UnsubmittedMonthlyReturnsRow])(any[HeaderCarrier])
      }
    }

    "must reject a non-deletable return" in {
      val service = mock[ManageService]
      when(
        service.checkUnsubmittedMonthlyReturnDeletion(any[String], any[Long])(any[HeaderCarrier])
      ).thenReturn(Future.successful(NotDeletable))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(bind[ManageService].toInstance(service))
          .build()

      running(application) {
        val result = route(application, FakeRequest(GET, routeUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must reject an instance id that is not authorised" in {
      val service            = mock[ManageService]
      val authorisationGuard = new FakeSchemeAuthorisationGuard(using ExecutionContext.global) {
        override def forAuthorisedInstanceId(instanceId: String): ActionFilter[DataRequest] =
          new ActionFilter[DataRequest] {
            override protected def executionContext: ExecutionContext = ExecutionContext.global

            override protected def filter[A](request: DataRequest[A]): Future[Option[Result]] =
              Future.successful(
                if (request.userAnswers.get(CisIdPage).contains(instanceId)) None
                else Some(Redirect(routes.JourneyRecoveryController.onPageLoad()))
              )
          }
      }
      val application        =
        new play.api.inject.guice.GuiceApplicationBuilder()
          .configure("play.http.router" -> "app.Routes")
          .overrides(
            bind[controllers.actions.DataRequiredAction].to[controllers.actions.DataRequiredActionImpl],
            bind[controllers.actions.IdentifierAction]
              .to(new controllers.actions.FakeIdentifierAction(false)(parsers)),
            bind[controllers.actions.DataRetrievalAction]
              .toInstance(new controllers.actions.FakeDataRetrievalAction(Some(userAnswersWithCisId))),
            bind[controllers.actions.FormpRdsReconcileAction].toInstance(
              new controllers.actions.FakeFormpRdsReconcileAction
            ),
            bind[controllers.actions.SchemeAuthorisationGuard].toInstance(authorisationGuard),
            bind[controllers.actions.ClientListStatusGuard].toInstance(
              new controllers.actions.FakeClientListStatusGuard(using ExecutionContext.global)
            ),
            bind[ManageService].toInstance(service)
          )
          .build()

      running(application) {
        val unauthorisedRoute = controllers.delete.routes.DeleteAmendedNilMonthlyReturnController
          .onPageLoadForInstance("different-instance", monthlyReturnId)
          .url
        val result            = route(application, FakeRequest(GET, unauthorisedRoute)).value

        status(result) mustEqual SEE_OTHER
        verify(service, never()).checkUnsubmittedMonthlyReturnDeletion(any[String], any[Long])(any[HeaderCarrier])
      }
    }
    "must redirect to Journey Recovery when the legacy submit fails" in {
      val service = mock[ManageService]
      when(service.checkUnsubmittedMonthlyReturnDeletion(any[models.UserAnswers], any[Long])(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val ua          =
        userAnswersWithCisId.set(queries.delete.UnsubmittedMonthlyReturnToDeleteQuery, deletableRow).success.value
      val application =
        applicationBuilder(userAnswers = Some(ua))
          .overrides(bind[ManageService].toInstance(service))
          .build()

      running(application) {
        val request =
          FakeRequest(POST, controllers.delete.routes.DeleteAmendedNilMonthlyReturnController.onSubmit().url)
            .withFormUrlEncodedBody(("value", "true"))
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
