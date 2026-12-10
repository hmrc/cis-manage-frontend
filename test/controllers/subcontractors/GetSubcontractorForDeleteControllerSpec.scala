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
import models.UserAnswers
import models.response.GetSubcontractorForDeleteResponse
import models.subcontractors.DeleteSubcontractorJourneyData
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.Mockito.{verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.CisIdPage
import pages.subcontractors.DeleteSubcontractorJourneyPage
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.SubcontractorService
import uk.gov.hmrc.http.UpstreamErrorResponse

import scala.concurrent.Future

class GetSubcontractorForDeleteControllerSpec extends SpecBase with MockitoSugar {

  val subbieResourceRef      = 10L
  val cisId                  = "123"
  val otherInstanceId        = "456"
  val otherSubbieResourceRef = 20L

  val okResponse =
    GetSubcontractorForDeleteResponse(
      subcontractorName = "Gamma Builders",
      subcontractorCanBeDeleted = true
    )

  val cannotDeleteResponse =
    GetSubcontractorForDeleteResponse(
      subcontractorName = "Gamma Builders",
      subcontractorCanBeDeleted = false
    )

  lazy val routeUrl: String =
    controllers.subcontractors.routes.GetSubcontractorForDeleteController
      .onPageLoad(subbieResourceRef)
      .url

  lazy val scopedRouteUrl: String =
    controllers.subcontractors.routes.GetSubcontractorForDeleteController
      .onPageLoadForInstance(cisId, subbieResourceRef)
      .url

  "GetSubcontractorForDeleteController" - {

    "must redirect to DeleteSubcontractorYesNoController when subcontractor can be deleted" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value

      val mockService = mock[SubcontractorService]

      when(
        mockService.getSubcontractorDeleteStatus(
          eqTo(cisId),
          eqTo(subbieResourceRef)
        )(any())
      ).thenReturn(
        Future.successful(okResponse)
      )

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubcontractorService].toInstance(mockService)
          )
          .build()

      running(application) {

        val request =
          FakeRequest(GET, routeUrl)

        val result =
          route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.subcontractors.routes.DeleteSubcontractorYesNoController
            .onPageLoad(subbieResourceRef)
            .url

        verify(mockService)
          .getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
      }
    }

    "must redirect to CannotDeleteSubcontractorController when subcontractor cannot be deleted" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value

      val mockService = mock[SubcontractorService]

      when(
        mockService.getSubcontractorDeleteStatus(
          eqTo(cisId),
          eqTo(subbieResourceRef)
        )(any())
      ).thenReturn(
        Future.successful(cannotDeleteResponse)
      )

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubcontractorService].toInstance(mockService)
          )
          .build()

      running(application) {

        val request =
          FakeRequest(GET, routeUrl)

        val result =
          route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.subcontractors.routes.CannotDeleteSubcontractorController
            .onPageLoad()
            .url

        verify(mockService)
          .getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
      }
    }

    "must redirect to JourneyRecovery when CisId is missing" in {

      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .build()

      running(application) {

        val request =
          FakeRequest(GET, routeUrl)

        val result =
          route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to the subcontractor list when the subcontractor is not found" in {

      val userAnswers = emptyUserAnswers.set(CisIdPage, cisId).success.value

      val mockService = mock[SubcontractorService]

      when(
        mockService.getSubcontractorDeleteStatus(
          eqTo(cisId),
          eqTo(subbieResourceRef)
        )(any())
      ).thenReturn(
        Future.failed(UpstreamErrorResponse("Subcontractor not found", NOT_FOUND, NOT_FOUND))
      )

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(bind[SubcontractorService].toInstance(mockService))
          .build()

      running(application) {

        val result = route(application, FakeRequest(GET, routeUrl)).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.subcontractors.routes.GetSubcontractorListController.onPageLoad().url
      }
    }

    "must redirect to JourneyRecovery when service fails" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value

      val mockService = mock[SubcontractorService]

      when(
        mockService.getSubcontractorDeleteStatus(
          eqTo(cisId),
          eqTo(subbieResourceRef)
        )(any())
      ).thenReturn(
        Future.failed(new RuntimeException("boom"))
      )

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubcontractorService].toInstance(mockService)
          )
          .build()

      running(application) {

        val request =
          FakeRequest(GET, routeUrl)

        val result =
          route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.JourneyRecoveryController.onPageLoad().url

        verify(mockService)
          .getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
      }
    }

    "scoped delete subcontractor journey" - {

      "must save scoped delete journey data and redirect to scoped DeleteSubcontractorYesNoController without overwriting other journeys" in {

        val otherContractorJourney =
          DeleteSubcontractorJourneyData(
            subcontractorName = "Other Contractor Builders",
            subbieResourceRef = subbieResourceRef,
            subcontractorCanBeDeleted = false
          )

        val otherSubcontractorJourney =
          DeleteSubcontractorJourneyData(
            subcontractorName = "Other Subcontractor Builders",
            subbieResourceRef = otherSubbieResourceRef,
            subcontractorCanBeDeleted = true
          )

        val legacyJourney =
          DeleteSubcontractorJourneyData(
            subcontractorName = "Legacy Builders",
            subbieResourceRef = 30L,
            subcontractorCanBeDeleted = false
          )

        val userAnswers =
          emptyUserAnswers
            .set(CisIdPage, otherInstanceId)
            .success
            .value
            .set(
              DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef),
              otherContractorJourney
            )
            .success
            .value
            .set(
              DeleteSubcontractorJourneyPage(cisId, otherSubbieResourceRef),
              otherSubcontractorJourney
            )
            .success
            .value
            .set(DeleteSubcontractorJourneyPage, legacyJourney)
            .success
            .value

        val mockService           = mock[SubcontractorService]
        val mockSessionRepository = mock[SessionRepository]

        when(
          mockService.getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
        ).thenReturn(
          Future.successful(okResponse)
        )

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        val application =
          applicationBuilder(
            userAnswers = Some(userAnswers),
            isAgent = true
          )
            .overrides(
              bind[SubcontractorService].toInstance(mockService),
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {

          val request =
            FakeRequest(GET, scopedRouteUrl)

          val result =
            route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.subcontractors.routes.DeleteSubcontractorYesNoController
              .onPageLoadForInstance(cisId, subbieResourceRef)
              .url

          verify(mockService)
            .getSubcontractorDeleteStatus(
              eqTo(cisId),
              eqTo(subbieResourceRef)
            )(any())

          val userAnswersCaptor =
            ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(userAnswersCaptor.capture())

          val updatedAnswers = userAnswersCaptor.getValue

          val expectedJourney =
            DeleteSubcontractorJourneyData(
              subcontractorName = okResponse.subcontractorName,
              subbieResourceRef = subbieResourceRef,
              subcontractorCanBeDeleted = true
            )

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage(cisId, subbieResourceRef)) mustBe Some(expectedJourney)

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef)) mustBe Some(
            otherContractorJourney
          )

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage(cisId, otherSubbieResourceRef)) mustBe Some(
            otherSubcontractorJourney
          )

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage) mustBe Some(legacyJourney)

          updatedAnswers
            .get(CisIdPage) mustBe Some(otherInstanceId)
        }
      }

      "must save scoped delete journey data and redirect to scoped CannotDeleteSubcontractorController when subcontractor cannot be deleted" in {

        val mockService           = mock[SubcontractorService]
        val mockSessionRepository = mock[SessionRepository]

        when(
          mockService.getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
        ).thenReturn(
          Future.successful(cannotDeleteResponse)
        )

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        val application =
          applicationBuilder(
            userAnswers = Some(emptyUserAnswers),
            isAgent = true
          )
            .overrides(
              bind[SubcontractorService].toInstance(mockService),
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {

          val request =
            FakeRequest(GET, scopedRouteUrl)

          val result =
            route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.subcontractors.routes.CannotDeleteSubcontractorController
              .onPageLoadForInstance(cisId, subbieResourceRef)
              .url

          verify(mockService)
            .getSubcontractorDeleteStatus(
              eqTo(cisId),
              eqTo(subbieResourceRef)
            )(any())

          val userAnswersCaptor =
            ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(userAnswersCaptor.capture())

          val updatedAnswers = userAnswersCaptor.getValue

          val expectedJourney =
            DeleteSubcontractorJourneyData(
              subcontractorName = cannotDeleteResponse.subcontractorName,
              subbieResourceRef = subbieResourceRef,
              subcontractorCanBeDeleted = false
            )

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage(cisId, subbieResourceRef)) mustBe Some(expectedJourney)

          updatedAnswers
            .get(DeleteSubcontractorJourneyPage) mustBe None

          updatedAnswers
            .get(CisIdPage) mustBe None
        }
      }

      "must redirect to the scoped subcontractor list when the subcontractor is not found" in {

        val userAnswers =
          emptyUserAnswers
            .set(CisIdPage, otherInstanceId)
            .success
            .value

        val mockService           = mock[SubcontractorService]
        val mockSessionRepository = mock[SessionRepository]

        when(
          mockService.getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
        ).thenReturn(
          Future.failed(UpstreamErrorResponse("Subcontractor not found", NOT_FOUND, NOT_FOUND))
        )

        val application =
          applicationBuilder(
            userAnswers = Some(userAnswers),
            isAgent = true
          )
            .overrides(
              bind[SubcontractorService].toInstance(mockService),
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {

          val result = route(application, FakeRequest(GET, scopedRouteUrl)).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.subcontractors.routes.GetSubcontractorListController
              .onPageLoadForInstance(cisId)
              .url

          verify(mockService)
            .getSubcontractorDeleteStatus(
              eqTo(cisId),
              eqTo(subbieResourceRef)
            )(any())

          verifyNoInteractions(mockSessionRepository)
        }
      }

      "must redirect to JourneyRecovery when scoped delete status retrieval fails" in {

        val userAnswers =
          emptyUserAnswers
            .set(CisIdPage, otherInstanceId)
            .success
            .value

        val mockService           = mock[SubcontractorService]
        val mockSessionRepository = mock[SessionRepository]

        when(
          mockService.getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
        ).thenReturn(
          Future.failed(new RuntimeException("boom"))
        )

        val application =
          applicationBuilder(
            userAnswers = Some(userAnswers),
            isAgent = true
          )
            .overrides(
              bind[SubcontractorService].toInstance(mockService),
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {

          val request =
            FakeRequest(GET, scopedRouteUrl)

          val result =
            route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            routes.JourneyRecoveryController.onPageLoad().url

          verify(mockService)
            .getSubcontractorDeleteStatus(
              eqTo(cisId),
              eqTo(subbieResourceRef)
            )(any())

          verifyNoInteractions(mockSessionRepository)
        }
      }

      "must redirect to JourneyRecovery when saving scoped delete journey data fails" in {

        val userAnswers =
          emptyUserAnswers
            .set(CisIdPage, otherInstanceId)
            .success
            .value

        val mockService           = mock[SubcontractorService]
        val mockSessionRepository = mock[SessionRepository]

        when(
          mockService.getSubcontractorDeleteStatus(
            eqTo(cisId),
            eqTo(subbieResourceRef)
          )(any())
        ).thenReturn(
          Future.successful(okResponse)
        )

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(
            Future.failed(new RuntimeException("Unable to save delete journey data"))
          )

        val application =
          applicationBuilder(
            userAnswers = Some(userAnswers),
            isAgent = true
          )
            .overrides(
              bind[SubcontractorService].toInstance(mockService),
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {

          val request =
            FakeRequest(GET, scopedRouteUrl)

          val result =
            route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            routes.JourneyRecoveryController.onPageLoad().url

          verify(mockService)
            .getSubcontractorDeleteStatus(
              eqTo(cisId),
              eqTo(subbieResourceRef)
            )(any())

          verify(mockSessionRepository).set(any[UserAnswers])
        }
      }
    }
  }
}
