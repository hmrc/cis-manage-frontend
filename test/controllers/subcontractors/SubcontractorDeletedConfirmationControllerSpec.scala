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
import pages.CisIdPage
import pages.subcontractors.DeletedSubcontractorPage
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.subcontractors.SubcontractorDeletedConfirmationView

class SubcontractorDeletedConfirmationControllerSpec extends SpecBase {

  private val cisId                  = "cis-123"
  private val otherInstanceId        = "cis-456"
  private val subbieResourceRef      = 10L
  private val otherSubbieResourceRef = 20L

  val userAnswers =
    emptyUserAnswers
      .set(CisIdPage, cisId)
      .success
      .value
      .set(DeletedSubcontractorPage, "ABC Contractors")
      .success
      .value

  private lazy val scopedRouteUrl =
    controllers.subcontractors.routes.SubcontractorDeletedConfirmationController
      .onPageLoadForInstance(cisId, subbieResourceRef)
      .url

  "SubcontractorDeletedConfirmationController" - {

    "must return OK and the correct view for a GET" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value
          .set(DeletedSubcontractorPage, "ABC Contractors")
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .build()

      running(application) {

        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.SubcontractorDeletedConfirmationController
              .onPageLoad()
              .url
          )

        val result =
          route(application, request).value

        val view =
          application.injector
            .instanceOf[SubcontractorDeletedConfirmationView]

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(
            "ABC Contractors",
            controllers.subcontractors.routes.GetSubcontractorListController
              .onPageLoad()
              .url,
            "#"
          )(
            request,
            messages(application)
          ).toString
      }
    }

    "must redirect to journey recovery when journey data is missing" in {

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .build()

      running(application) {

        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.SubcontractorDeletedConfirmationController
              .onPageLoad()
              .url
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.routes.JourneyRecoveryController
            .onPageLoad()
            .url
      }
    }

    "scoped subcontractor deleted confirmation" - {

      val userAnswersWithOtherConfirmations =
        emptyUserAnswers
          .set(CisIdPage, otherInstanceId)
          .success
          .value
          .set(DeletedSubcontractorPage, "Legacy Contractors")
          .success
          .value
          .set(
            DeletedSubcontractorPage(otherInstanceId, subbieResourceRef),
            "Other Contractor Builders"
          )
          .success
          .value
          .set(
            DeletedSubcontractorPage(cisId, otherSubbieResourceRef),
            "Other Subcontractor Builders"
          )
          .success
          .value

      "must return OK with the correct scoped subcontractor name and list retrieval URL" in {

        val userAnswers =
          userAnswersWithOtherConfirmations
            .set(
              DeletedSubcontractorPage(cisId, subbieResourceRef),
              "ABC Contractors"
            )
            .success
            .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

        running(application) {

          val request = FakeRequest(GET, scopedRouteUrl)
          val result  = route(application, request).value
          val view    = application.injector.instanceOf[SubcontractorDeletedConfirmationView]

          status(result) mustEqual OK

          contentAsString(result) mustEqual
            view(
              "ABC Contractors",
              controllers.subcontractors.routes.GetSubcontractorListController
                .onPageLoadForInstance(cisId)
                .url,
              "#"
            )(viewRequest(request, isAgent = true), messages(application)).toString
        }
      }

      "must return OK for a scoped GET when the shared CisIdPage is missing" in {

        val userAnswers =
          emptyUserAnswers
            .set(
              DeletedSubcontractorPage(cisId, subbieResourceRef),
              "ABC Contractors"
            )
            .success
            .value

        val application =
          applicationBuilder(userAnswers = Some(userAnswers), isAgent = true).build()

        running(application) {

          val request = FakeRequest(GET, scopedRouteUrl)
          val result  = route(application, request).value
          val view    = application.injector.instanceOf[SubcontractorDeletedConfirmationView]

          status(result) mustEqual OK

          contentAsString(result) mustEqual
            view(
              "ABC Contractors",
              controllers.subcontractors.routes.GetSubcontractorListController
                .onPageLoadForInstance(cisId)
                .url,
              "#"
            )(viewRequest(request, isAgent = true), messages(application)).toString
        }
      }

      "must redirect to Journey Recovery when the scoped confirmation is missing but other confirmations exist" in {

        val application =
          applicationBuilder(
            userAnswers = Some(userAnswersWithOtherConfirmations),
            isAgent = true
          ).build()

        running(application) {

          val result =
            route(application, FakeRequest(GET, scopedRouteUrl)).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }
  }
}
