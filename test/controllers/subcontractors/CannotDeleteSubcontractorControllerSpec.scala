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
import models.NormalMode
import models.response.GetSubcontractorListResponse
import models.subcontractors.DeleteSubcontractorJourneyData
import pages.CisIdPage
import pages.subcontractors.{DeleteSubcontractorJourneyPage, SubcontractorListPage}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.subcontractors.CannotDeleteSubcontractorView

class CannotDeleteSubcontractorControllerSpec extends SpecBase {

  private val subcontractorName = "Gamma Builders"
  private val instanceId        = "1"
  private val otherInstanceId   = "2"
  private val subbieResourceRef = 10L

  private val journeyData =
    DeleteSubcontractorJourneyData(
      subcontractorName = subcontractorName,
      subbieResourceRef = subbieResourceRef,
      subcontractorCanBeDeleted = false
    )

  private lazy val scopedRouteUrl =
    controllers.subcontractors.routes.CannotDeleteSubcontractorController
      .onPageLoadForInstance(instanceId, subbieResourceRef)
      .url

  "CannotDeleteSubcontractorController" - {

    "must return OK and the correct view for a GET" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, "1")
          .success
          .value
          .set(
            DeleteSubcontractorJourneyPage,
            DeleteSubcontractorJourneyData(
              subcontractorName = subcontractorName,
              subbieResourceRef = 10L,
              subcontractorCanBeDeleted = false
            )
          )
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {

        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.CannotDeleteSubcontractorController
              .onPageLoad()
              .url
          )

        val result = route(application, request).value

        val view =
          application.injector.instanceOf[CannotDeleteSubcontractorView]

        val subcontractorsPageUrl =
          controllers.subcontractors.routes.SubcontractorsListController
            .onPageLoad("1", NormalMode)
            .url

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(
            subcontractorName,
            subcontractorsPageUrl
          )(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery when journey data is missing" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, "1")
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {

        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.CannotDeleteSubcontractorController
              .onPageLoad()
              .url
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery when subcontractor can be deleted" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, "1")
          .success
          .value
          .set(
            DeleteSubcontractorJourneyPage,
            DeleteSubcontractorJourneyData(
              subcontractorName = subcontractorName,
              subbieResourceRef = 10L,
              subcontractorCanBeDeleted = true
            )
          )
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {

        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.CannotDeleteSubcontractorController
              .onPageLoad()
              .url
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "scoped cannot delete subcontractor journey" - {

      val otherJourney =
        journeyData.copy(subcontractorName = "Other Contractor Builders")

      val userAnswersWithOtherJourneys =
        emptyUserAnswers
          .set(CisIdPage, otherInstanceId)
          .success
          .value
          .set(DeleteSubcontractorJourneyPage, otherJourney)
          .success
          .value
          .set(DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef), otherJourney)
          .success
          .value

      val userAnswersWithScopedJourney =
        userAnswersWithOtherJourneys
          .set(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef), journeyData)
          .success
          .value

      "must return OK with the correct scoped subcontractor name and list URL" in {

        val userAnswers =
          userAnswersWithScopedJourney
            .set(SubcontractorListPage(instanceId), GetSubcontractorListResponse(Seq.empty))
            .success
            .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

        running(application) {

          val request = FakeRequest(GET, scopedRouteUrl)
          val result  = route(application, request).value
          val view    = application.injector.instanceOf[CannotDeleteSubcontractorView]

          val subcontractorsPageUrl =
            controllers.subcontractors.routes.SubcontractorsListController
              .onPageLoadForInstance(instanceId, NormalMode)
              .url

          status(result) mustEqual OK

          contentAsString(result) mustEqual
            view(subcontractorName, subcontractorsPageUrl)(
              viewRequest(request, isAgent = true),
              messages(application)
            ).toString
        }
      }

      "must use the scoped list retrieval URL when the scoped list is missing" in {

        val userAnswers =
          emptyUserAnswers
            .set(DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef), journeyData)
            .success
            .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

        running(application) {

          val request = FakeRequest(GET, scopedRouteUrl)
          val result  = route(application, request).value
          val view    = application.injector.instanceOf[CannotDeleteSubcontractorView]

          val subcontractorsPageUrl =
            controllers.subcontractors.routes.GetSubcontractorListController
              .onPageLoadForInstance(instanceId)
              .url

          status(result) mustEqual OK

          contentAsString(result) mustEqual
            view(subcontractorName, subcontractorsPageUrl)(
              viewRequest(request, isAgent = true),
              messages(application)
            ).toString
        }
      }

      "must redirect to Journey Recovery when scoped journey data is missing or invalid" in {

        val invalidUserAnswers =
          userAnswersWithScopedJourney
            .set(
              DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef),
              journeyData.copy(subbieResourceRef = 20L)
            )
            .success
            .value

        Seq(userAnswersWithOtherJourneys, invalidUserAnswers).foreach { userAnswers =>

          val application =
            applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

          running(application) {

            val result =
              route(application, FakeRequest(GET, scopedRouteUrl)).value

            status(result) mustEqual SEE_OTHER

            redirectLocation(result).value mustEqual
              routes.JourneyRecoveryController.onPageLoad().url
          }
        }
      }

      "must redirect to Journey Recovery when the scoped subcontractor can be deleted" in {

        val userAnswers =
          userAnswersWithScopedJourney
            .set(
              DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef),
              journeyData.copy(subcontractorCanBeDeleted = true)
            )
            .success
            .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

        running(application) {

          val result =
            route(application, FakeRequest(GET, scopedRouteUrl)).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }
  }
}
