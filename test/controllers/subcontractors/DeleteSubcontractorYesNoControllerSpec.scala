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

import base.SpecBase
import controllers.routes
import controllers.subcontractors.routes as subcontractorRoutes
import forms.subcontractors.DeleteSubcontractorYesNoFormProvider
import models.audit.DeleteSubcontractorAuditEventModel
import models.response.{GetSubcontractor, GetSubcontractorForDeleteResponse, GetSubcontractorListResponse}
import models.subcontractors.DeleteSubcontractorJourneyData
import models.{NormalMode, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{never, verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.CisIdPage
import pages.subcontractors.{DeleteSubcontractorJourneyPage, DeleteSubcontractorYesNoPage, DeletedSubcontractorPage, SubcontractorListPage}
import play.api.data.Form
import play.api.inject.bind
import play.api.mvc.{Call, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.{AuditService, SubcontractorService}
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.play.audit.http.connector.AuditResult
import views.html.subcontractors.DeleteSubcontractorYesNoView

import scala.concurrent.Future

class DeleteSubcontractorYesNoControllerSpec extends SpecBase with MockitoSugar {

  private val form                   = new DeleteSubcontractorYesNoFormProvider()()
  private val subcontractorName      = "subcontractor Name"
  private val cisId                  = "1"
  private val otherInstanceId        = "2"
  private val subbieResourceRef      = 10L
  private val otherSubbieResourceRef = 20L
  private val freshName              = "Correct Name From Delete Status"

  private val deleteSubcontractorYesNoRoute =
    subcontractorRoutes.DeleteSubcontractorYesNoController.onPageLoad(subbieResourceRef).url

  private val scopedRoute =
    subcontractorRoutes.DeleteSubcontractorYesNoController
      .onPageLoadForInstance(cisId, subbieResourceRef)
      .url

  private val scopedSubmitRoute =
    subcontractorRoutes.DeleteSubcontractorYesNoController
      .onSubmitForInstance(cisId, subbieResourceRef)
      .url

  private val journeyData =
    DeleteSubcontractorJourneyData(
      subcontractorName = subcontractorName,
      subbieResourceRef = subbieResourceRef,
      subcontractorCanBeDeleted = true
    )

  private val freshDeleteStatus =
    GetSubcontractorForDeleteResponse(
      subcontractorName = freshName,
      subcontractorCanBeDeleted = true
    )

  private val listSubcontractor = GetSubcontractor(
    subcontractorId = 1L,
    utr = None,
    pageVisited = None,
    partnerUtr = None,
    crn = None,
    firstName = None,
    nino = None,
    secondName = None,
    surname = None,
    partnershipTradingName = None,
    tradingName = Some(subcontractorName),
    subcontractorType = Some("soleTrader"),
    addressLine1 = None,
    addressLine2 = None,
    addressLine3 = None,
    addressLine4 = None,
    country = None,
    postcode = None,
    emailAddress = None,
    phoneNumber = None,
    mobilePhoneNumber = None,
    worksReferenceNumber = None,
    createDate = None,
    lastUpdate = None,
    subbieResourceRef = Some(subbieResourceRef),
    matched = None,
    autoVerified = None,
    verified = None,
    verificationNumber = None,
    taxTreatment = None,
    verificationDate = None,
    version = None,
    updatedTaxTreatment = None,
    lastMonthlyReturnDate = None,
    pendingVerifications = None
  )

  private val listResponse = GetSubcontractorListResponse(Seq(listSubcontractor))

  private val otherListResponse = GetSubcontractorListResponse(
    Seq(
      listSubcontractor.copy(
        tradingName = Some("Other Contractor Name"),
        subcontractorType = Some("company")
      )
    )
  )

  private val otherJourney =
    journeyData.copy(subcontractorName = "Other Contractor Name")

  private val otherSubcontractorJourney =
    journeyData.copy(
      subcontractorName = "Other Subcontractor Name",
      subbieResourceRef = otherSubbieResourceRef
    )

  private val userAnswersWithJourney =
    emptyUserAnswers
      .set(CisIdPage, cisId)
      .success
      .value
      .set(DeleteSubcontractorJourneyPage, journeyData)
      .success
      .value

  private val userAnswersWithOtherJourneys =
    emptyUserAnswers
      .set(CisIdPage, otherInstanceId)
      .success
      .value
      .set(DeleteSubcontractorJourneyPage, otherJourney)
      .success
      .value
      .set(DeleteSubcontractorYesNoPage, true)
      .success
      .value
      .set(DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef), otherJourney)
      .success
      .value
      .set(DeleteSubcontractorJourneyPage(cisId, otherSubbieResourceRef), otherSubcontractorJourney)
      .success
      .value
      .set(SubcontractorListPage, otherListResponse)
      .success
      .value
      .set(SubcontractorListPage(otherInstanceId), otherListResponse)
      .success
      .value
      .set(DeletedSubcontractorPage, "Legacy Deleted Name")
      .success
      .value
      .set(DeletedSubcontractorPage(otherInstanceId, subbieResourceRef), "Other Deleted Name")
      .success
      .value
      .set(DeletedSubcontractorPage(cisId, otherSubbieResourceRef), "Another Deleted Name")
      .success
      .value

  private val userAnswersWithScopedJourney =
    userAnswersWithOtherJourneys
      .set(DeleteSubcontractorJourneyPage(cisId, subbieResourceRef), journeyData)
      .success
      .value
      .set(SubcontractorListPage(cisId), listResponse)
      .success
      .value

  private class Setup(userAnswers: Option[UserAnswers], isAgent: Boolean) {

    val mockSubcontractorService = mock[SubcontractorService]
    val mockSessionRepository    = mock[SessionRepository]
    val mockAuditService         = mock[AuditService]

    when(mockSessionRepository.set(any[UserAnswers]))
      .thenReturn(Future.successful(true))

    when(mockAuditService.sendEvent(any())(any(), any()))
      .thenReturn(Future.successful(AuditResult.Success))

    val application =
      applicationBuilder(userAnswers = userAnswers, isAgent = isAgent)
        .overrides(
          bind[SubcontractorService].toInstance(mockSubcontractorService),
          bind[SessionRepository].toInstance(mockSessionRepository),
          bind[AuditService].toInstance(mockAuditService)
        )
        .build()

    def get(url: String = deleteSubcontractorYesNoRoute): Future[Result] =
      route(application, FakeRequest(GET, url)).value

    def post(value: String, url: String = deleteSubcontractorYesNoRoute): Future[Result] =
      route(application, FakeRequest(POST, url).withFormUrlEncodedBody("value" -> value)).value

    def stubDelete(): Unit =
      when(mockSubcontractorService.deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any()))
        .thenReturn(Future.unit)

    def stubDeleteStatus(response: GetSubcontractorForDeleteResponse = freshDeleteStatus): Unit =
      when(mockSubcontractorService.getSubcontractorDeleteStatus(eqTo(cisId), eqTo(subbieResourceRef))(any()))
        .thenReturn(Future.successful(response))

    def savedAnswers: UserAnswers = {
      val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
      verify(mockSessionRepository).set(captor.capture())
      captor.getValue
    }

    def verifyAudit(name: String, subcontractorType: Option[String]): Unit =
      verify(mockAuditService).sendEvent(
        eqTo(
          DeleteSubcontractorAuditEventModel(
            cisId = cisId,
            subcontractorName = name,
            subcontractorResourceRef = subbieResourceRef,
            typeOfSubcontractor = subcontractorType
          )
        )
      )(any(), any())

    def checkGetView(
      name: String,
      expectedForm: Form[Boolean] = form,
      url: String = deleteSubcontractorYesNoRoute,
      instanceId: Option[String] = None,
      resourceRef: Long = subbieResourceRef
    ): Unit = {
      val request = FakeRequest(GET, url)
      val result  = route(application, request).value
      val view    = application.injector.instanceOf[DeleteSubcontractorYesNoView]

      status(result) mustBe OK

      contentAsString(result) mustEqual
        view(resourceRef, name, expectedForm, NormalMode, instanceId)(
          viewRequest(request, isAgent),
          messages(application)
        ).toString
    }

    def checkInvalidForm(url: String, instanceId: Option[String] = None): Unit = {
      val request   = FakeRequest(POST, url).withFormUrlEncodedBody("value" -> "")
      val result    = route(application, request).value
      val boundForm = form.bind(Map("value" -> ""))
      val view      = application.injector.instanceOf[DeleteSubcontractorYesNoView]

      status(result) mustBe BAD_REQUEST

      contentAsString(result) mustEqual
        view(subbieResourceRef, subcontractorName, boundForm, NormalMode, instanceId)(
          viewRequest(request, isAgent),
          messages(application)
        ).toString
    }

    def verifyNoDeletion(): Unit =
      verifyNoInteractions(mockSubcontractorService, mockSessionRepository, mockAuditService)
  }

  private def withSetup(
    userAnswers: Option[UserAnswers],
    isAgent: Boolean = false
  )(test: Setup => Unit): Unit = {
    val setup = new Setup(userAnswers, isAgent)
    running(setup.application) {
      test(setup)
    }
  }

  private def checkRedirect(result: Future[Result], expected: Call): Unit = {
    status(result) mustBe SEE_OTHER
    redirectLocation(result).value mustBe expected.url
  }

  "DeleteSubcontractorYesNo Controller" - {

    "must return OK and the correct view for a GET" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        setup.checkGetView(subcontractorName)
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {
      val userAnswers =
        userAnswersWithJourney.set(DeleteSubcontractorYesNoPage, true).success.value

      withSetup(Some(userAnswers)) { setup =>
        setup.checkGetView(subcontractorName, form.fill(true))
      }
    }

    "must use the name from SubcontractorListPage on a GET, not the session journey name" in {
      val response = GetSubcontractorListResponse(
        Seq(listSubcontractor.copy(tradingName = Some("Correct Name From List")))
      )

      val userAnswers =
        userAnswersWithJourney.set(SubcontractorListPage, response).success.value

      withSetup(Some(userAnswers)) { setup =>
        setup.checkGetView("Correct Name From List")
      }
    }

    "must delete the subcontractor and redirect to confirmation when Yes is submitted" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        setup.stubDelete()

        checkRedirect(
          setup.post("true"),
          subcontractorRoutes.SubcontractorDeletedConfirmationController.onPageLoad()
        )

        verify(setup.mockSubcontractorService)
          .deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any())
      }
    }

    "must send a deleteSubcontractor audit event when Yes is submitted successfully" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        setup.stubDelete()

        status(setup.post("true")) mustBe SEE_OTHER

        setup.verifyAudit(subcontractorName, None)
      }
    }

    "must include typeOfSubcontractor in the audit event when available from SubcontractorListPage" in {
      val userAnswers =
        userAnswersWithJourney.set(SubcontractorListPage, listResponse).success.value

      withSetup(Some(userAnswers)) { setup =>
        setup.stubDelete()

        status(setup.post("true")) mustBe SEE_OTHER

        setup.verifyAudit(subcontractorName, Some("soletrader"))
      }
    }

    "must redirect to Journey Recovery when Yes is submitted and delete fails" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        when(setup.mockSubcontractorService.deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any()))
          .thenReturn(Future.failed(new RuntimeException("delete failed")))

        checkRedirect(setup.post("true"), routes.JourneyRecoveryController.onPageLoad())
      }
    }

    "must use the name from SubcontractorListPage for the confirmation page, not the session journey name" in {
      val response = GetSubcontractorListResponse(
        Seq(listSubcontractor.copy(tradingName = Some("Correct Name From List")))
      )

      val userAnswers =
        userAnswersWithJourney.set(SubcontractorListPage, response).success.value

      withSetup(Some(userAnswers)) { setup =>
        setup.stubDelete()

        checkRedirect(
          setup.post("true"),
          subcontractorRoutes.SubcontractorDeletedConfirmationController.onPageLoad()
        )

        setup.savedAnswers.get(DeletedSubcontractorPage) mustBe Some("Correct Name From List")
      }
    }

    "must redirect to SubcontractorsListController when No is submitted" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        checkRedirect(
          setup.post("false"),
          subcontractorRoutes.SubcontractorsListController.onPageLoad(cisId, NormalMode)
        )

        setup.verifyNoDeletion()
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {
      withSetup(Some(userAnswersWithJourney)) { setup =>
        setup.checkInvalidForm(deleteSubcontractorYesNoRoute)
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {
      withSetup(None) { setup =>
        checkRedirect(setup.get(), routes.JourneyRecoveryController.onPageLoad())
      }
    }

    "must redirect to CannotDeleteSubcontractorController when canBeDeleted is false" in {
      val userAnswers =
        userAnswersWithJourney
          .set(DeleteSubcontractorJourneyPage, journeyData.copy(subcontractorCanBeDeleted = false))
          .success
          .value

      withSetup(Some(userAnswers)) { setup =>
        checkRedirect(
          setup.get(),
          subcontractorRoutes.CannotDeleteSubcontractorController.onPageLoad()
        )
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {
      withSetup(None) { setup =>
        checkRedirect(setup.post("true"), routes.JourneyRecoveryController.onPageLoad())
      }
    }

    "scoped delete subcontractor journey" - {

      "must display the correct scoped journey with an unanswered form for each contractor and subcontractor" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.checkGetView(
            subcontractorName,
            url = scopedRoute,
            instanceId = Some(cisId)
          )

          setup.checkGetView(
            otherJourney.subcontractorName,
            url = subcontractorRoutes.DeleteSubcontractorYesNoController
              .onPageLoadForInstance(otherInstanceId, subbieResourceRef)
              .url,
            instanceId = Some(otherInstanceId)
          )

          setup.checkGetView(
            otherSubcontractorJourney.subcontractorName,
            url = subcontractorRoutes.DeleteSubcontractorYesNoController
              .onPageLoadForInstance(cisId, otherSubbieResourceRef)
              .url,
            instanceId = Some(cisId),
            resourceRef = otherSubbieResourceRef
          )
        }
      }

      "must display the scoped journey without a shared CisIdPage" in {
        val userAnswers =
          emptyUserAnswers
            .set(DeleteSubcontractorJourneyPage(cisId, subbieResourceRef), journeyData)
            .success
            .value

        withSetup(Some(userAnswers), isAgent = true) { setup =>
          setup.checkGetView(
            subcontractorName,
            url = scopedRoute,
            instanceId = Some(cisId)
          )
        }
      }

      "must delete the correct scoped subcontractor, audit it and preserve other journeys" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.stubDeleteStatus()
          setup.stubDelete()

          checkRedirect(
            setup.post("true", scopedSubmitRoute),
            subcontractorRoutes.SubcontractorDeletedConfirmationController
              .onPageLoadForInstance(cisId, subbieResourceRef)
          )

          val ordered = org.mockito.Mockito.inOrder(setup.mockSubcontractorService)

          ordered
            .verify(setup.mockSubcontractorService)
            .getSubcontractorDeleteStatus(eqTo(cisId), eqTo(subbieResourceRef))(any())

          ordered
            .verify(setup.mockSubcontractorService)
            .deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any())

          ordered.verifyNoMoreInteractions()

          setup.verifyAudit(freshName, Some("soletrader"))

          val updatedAnswers = setup.savedAnswers

          updatedAnswers.get(DeletedSubcontractorPage(cisId, subbieResourceRef)) mustBe Some(freshName)
          updatedAnswers.get(DeleteSubcontractorJourneyPage(cisId, subbieResourceRef)) mustBe None
          updatedAnswers.get(SubcontractorListPage(cisId)) mustBe None

          updatedAnswers.get(DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef)) mustBe Some(
            otherJourney
          )
          updatedAnswers.get(DeleteSubcontractorJourneyPage(cisId, otherSubbieResourceRef)) mustBe Some(
            otherSubcontractorJourney
          )
          updatedAnswers.get(SubcontractorListPage(otherInstanceId)) mustBe Some(otherListResponse)
          updatedAnswers.get(DeletedSubcontractorPage(otherInstanceId, subbieResourceRef)) mustBe Some(
            "Other Deleted Name"
          )
          updatedAnswers.get(DeletedSubcontractorPage(cisId, otherSubbieResourceRef)) mustBe Some(
            "Another Deleted Name"
          )

          updatedAnswers.get(DeleteSubcontractorJourneyPage) mustBe Some(otherJourney)
          updatedAnswers.get(DeleteSubcontractorYesNoPage) mustBe Some(true)
          updatedAnswers.get(SubcontractorListPage) mustBe Some(otherListResponse)
          updatedAnswers.get(DeletedSubcontractorPage) mustBe Some("Legacy Deleted Name")
          updatedAnswers.get(CisIdPage) mustBe Some(otherInstanceId)
        }
      }

      "must not use another contractor's list for audit data when the scoped list is missing" in {
        val userAnswers =
          userAnswersWithScopedJourney.remove(SubcontractorListPage(cisId)).success.value

        withSetup(Some(userAnswers), isAgent = true) { setup =>
          setup.stubDeleteStatus()
          setup.stubDelete()

          checkRedirect(
            setup.post("true", scopedSubmitRoute),
            subcontractorRoutes.SubcontractorDeletedConfirmationController
              .onPageLoadForInstance(cisId, subbieResourceRef)
          )

          setup.verifyAudit(freshName, None)
        }
      }

      "must redirect to the scoped subcontractor list when No is submitted" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          checkRedirect(
            setup.post("false", scopedSubmitRoute),
            subcontractorRoutes.SubcontractorsListController.onPageLoadForInstance(cisId, NormalMode)
          )

          setup.verifyNoDeletion()
        }
      }

      "must return a Bad Request with the scoped view when invalid data is submitted" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.checkInvalidForm(scopedSubmitRoute, Some(cisId))
          setup.verifyNoDeletion()
        }
      }

      "must redirect to Journey Recovery when the scoped journey is missing or invalid" in {
        val invalidAnswers =
          userAnswersWithScopedJourney
            .set(
              DeleteSubcontractorJourneyPage(cisId, subbieResourceRef),
              journeyData.copy(subbieResourceRef = otherSubbieResourceRef)
            )
            .success
            .value

        Seq(userAnswersWithOtherJourneys, invalidAnswers).foreach { userAnswers =>
          withSetup(Some(userAnswers), isAgent = true) { setup =>
            checkRedirect(setup.get(scopedRoute), routes.JourneyRecoveryController.onPageLoad())
            checkRedirect(setup.post("true", scopedSubmitRoute), routes.JourneyRecoveryController.onPageLoad())

            setup.verifyNoDeletion()
          }
        }
      }

      "must redirect to scoped CannotDeleteSubcontractorController when cached eligibility is false" in {
        val userAnswers =
          userAnswersWithScopedJourney
            .set(
              DeleteSubcontractorJourneyPage(cisId, subbieResourceRef),
              journeyData.copy(subcontractorCanBeDeleted = false)
            )
            .success
            .value

        withSetup(Some(userAnswers), isAgent = true) { setup =>
          val expectedRoute =
            subcontractorRoutes.CannotDeleteSubcontractorController
              .onPageLoadForInstance(cisId, subbieResourceRef)

          checkRedirect(setup.get(scopedRoute), expectedRoute)
          checkRedirect(setup.post("true", scopedSubmitRoute), expectedRoute)

          setup.verifyNoDeletion()
        }
      }

      "must not delete when the latest delete status says the subcontractor cannot be deleted" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.stubDeleteStatus(freshDeleteStatus.copy(subcontractorCanBeDeleted = false))

          checkRedirect(
            setup.post("true", scopedSubmitRoute),
            subcontractorRoutes.GetSubcontractorForDeleteController.onPageLoadForInstance(cisId, subbieResourceRef)
          )

          verify(setup.mockSubcontractorService, never())
            .deleteSubcontractor(any[String], any[Long])(any())

          verifyNoInteractions(setup.mockSessionRepository, setup.mockAuditService)
        }
      }

      "must redirect to the scoped list when the latest delete status returns NOT_FOUND" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          when(setup.mockSubcontractorService.getSubcontractorDeleteStatus(eqTo(cisId), eqTo(subbieResourceRef))(any()))
            .thenReturn(Future.failed(UpstreamErrorResponse("Not found", NOT_FOUND, NOT_FOUND)))

          checkRedirect(
            setup.post("true", scopedSubmitRoute),
            subcontractorRoutes.GetSubcontractorListController.onPageLoadForInstance(cisId)
          )

          verify(setup.mockSubcontractorService, never())
            .deleteSubcontractor(any[String], any[Long])(any())

          verifyNoInteractions(setup.mockSessionRepository, setup.mockAuditService)
        }
      }

      "must redirect to Journey Recovery when scoped delete status retrieval fails" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          when(setup.mockSubcontractorService.getSubcontractorDeleteStatus(eqTo(cisId), eqTo(subbieResourceRef))(any()))
            .thenReturn(Future.failed(new RuntimeException("delete status failed")))

          checkRedirect(setup.post("true", scopedSubmitRoute), routes.JourneyRecoveryController.onPageLoad())

          verify(setup.mockSubcontractorService, never())
            .deleteSubcontractor(any[String], any[Long])(any())

          verifyNoInteractions(setup.mockSessionRepository, setup.mockAuditService)
        }
      }

      "must redirect to the scoped list when deletion returns NOT_FOUND" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.stubDeleteStatus()

          when(setup.mockSubcontractorService.deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any()))
            .thenReturn(Future.failed(UpstreamErrorResponse("Not found", NOT_FOUND, NOT_FOUND)))

          checkRedirect(
            setup.post("true", scopedSubmitRoute),
            subcontractorRoutes.GetSubcontractorListController.onPageLoadForInstance(cisId)
          )

          verifyNoInteractions(setup.mockSessionRepository, setup.mockAuditService)
        }
      }

      "must redirect to Journey Recovery when scoped deletion fails" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.stubDeleteStatus()

          when(setup.mockSubcontractorService.deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any()))
            .thenReturn(Future.failed(new RuntimeException("delete failed")))

          checkRedirect(setup.post("true", scopedSubmitRoute), routes.JourneyRecoveryController.onPageLoad())

          verifyNoInteractions(setup.mockSessionRepository, setup.mockAuditService)
        }
      }

      "must redirect to Journey Recovery when session cleanup fails after successful deletion" in {
        withSetup(Some(userAnswersWithScopedJourney), isAgent = true) { setup =>
          setup.stubDeleteStatus()
          setup.stubDelete()

          when(setup.mockSessionRepository.set(any[UserAnswers]))
            .thenReturn(Future.failed(new RuntimeException("session cleanup failed")))

          checkRedirect(setup.post("true", scopedSubmitRoute), routes.JourneyRecoveryController.onPageLoad())

          verify(setup.mockSubcontractorService)
            .deleteSubcontractor(eqTo(cisId), eqTo(subbieResourceRef))(any())

          setup.verifyAudit(freshName, Some("soletrader"))
        }
      }
    }
  }
}
