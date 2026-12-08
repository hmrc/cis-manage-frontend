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
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.subcontractors.NoSubcontractorsExistView

class NoSubcontractorsExistControllerSpec extends SpecBase {

  "NoSubcontractorsExist Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request =
          FakeRequest(GET, controllers.subcontractors.routes.NoSubcontractorsExistController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[NoSubcontractorsExistView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view("1")(request, messages(application)).toString
      }
    }

    "must return OK and the correct scoped view using the supplied instanceId" in {

      val instanceId = "2"

      val application = applicationBuilder(
        userAnswers = Some(userAnswersWithCisId),
        isAgent = true
      ).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.NoSubcontractorsExistController.onPageLoadForInstance(instanceId).url
          )

        val result = route(application, request).value

        val view = application.injector.instanceOf[NoSubcontractorsExistView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(instanceId)(
            viewRequest(request, isAgent = true),
            messages(application)
          ).toString
      }
    }

    "must return OK and the correct scoped view when the shared CisIdPage is missing" in {

      val instanceId = "2"

      val application = applicationBuilder(
        userAnswers = Some(emptyUserAnswers),
        isAgent = true
      ).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            controllers.subcontractors.routes.NoSubcontractorsExistController.onPageLoadForInstance(instanceId).url
          )

        val result = route(application, request).value

        val view = application.injector.instanceOf[NoSubcontractorsExistView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(instanceId)(
            viewRequest(request, isAgent = true),
            messages(application)
          ).toString
      }
    }
  }
}
