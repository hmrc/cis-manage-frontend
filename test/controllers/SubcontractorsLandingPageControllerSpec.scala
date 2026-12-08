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

package controllers

import base.UnitSpec
import config.FrontendAppConfig
import pages.CisIdPage
import play.api.i18n.Messages
import play.api.mvc.Request
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.SubcontractorsLandingPageView

class SubcontractorsLandingPageControllerSpec extends UnitSpec {

  import org.mockito.ArgumentCaptor
  import org.mockito.ArgumentMatchers.any
  import org.mockito.Mockito.{clearInvocations, verify, when}
  import play.twirl.api.Html

  implicit val appConfig: FrontendAppConfig = mock[FrontendAppConfig]

  private val stubView                    = mock[SubcontractorsLandingPageView]
  private val stubContent                 = "Subcontractors Landing Page"
  private val cisAccountUrl               = "/manage-example"
  private val addSubcontractorUrl         = "/subcontractor"
  private val addSubcontractorMultiTabUrl = s"/subcontractor/add/type-of-subcontractor/start/$cisId"

  when(appConfig.constructionIndustryOrgAccountUrl)
    .thenReturn(cisAccountUrl)

  when(appConfig.cisTypeOfSubcontractorUrl)
    .thenReturn(addSubcontractorUrl)

  when(appConfig.cisTypeOfSubcontractorMultiTabUrl(cisId))
    .thenReturn(addSubcontractorMultiTabUrl)

  when(
    stubView.apply(
      any[String],
      any[String],
      any[String]
    )(
      any[Request[_]],
      any[Messages]
    )
  ).thenReturn(Html(stubContent))

  private val controllerUnderTest =
    new SubcontractorsLandingPageController(mockControllerComponents, stubView)

  "SubcontractorsLandingPageController" - {

    "must return OK and use legacy subcontractor URLs when multi-tab is disabled" in {
      clearInvocations(stubView)

      when(appConfig.multiTabEnabled).thenReturn(false)

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value

      mockControllerComponents.setUserAnswers(Some(userAnswers))

      val result = controllerUnderTest.onPageLoad(cisId)(FakeRequest())

      status(result) mustBe OK
      contentAsString(result) mustEqual stubContent

      val cisAccountUrlCaptor        = ArgumentCaptor.forClass(classOf[String])
      val viewSubcontractorUrlCaptor = ArgumentCaptor.forClass(classOf[String])
      val addSubcontractorUrlCaptor  = ArgumentCaptor.forClass(classOf[String])

      verify(stubView).apply(
        cisAccountUrlCaptor.capture(),
        viewSubcontractorUrlCaptor.capture(),
        addSubcontractorUrlCaptor.capture()
      )(
        any[Request[_]],
        any[Messages]
      )

      cisAccountUrlCaptor.getValue mustBe cisAccountUrl

      viewSubcontractorUrlCaptor.getValue mustBe
        controllers.subcontractors.routes.GetSubcontractorListController
          .onPageLoad()
          .url

      addSubcontractorUrlCaptor.getValue mustBe addSubcontractorUrl
    }

    "must use scoped view and add subcontractor URLs when multi-tab is enabled" in {
      clearInvocations(stubView)

      when(appConfig.multiTabEnabled).thenReturn(true)

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, "other-cis-id")
        .success
        .value

      mockControllerComponents.setUserAnswers(Some(userAnswers))

      val result = controllerUnderTest.onPageLoad(cisId)(FakeRequest())

      status(result) mustBe OK
      contentAsString(result) mustEqual stubContent

      val cisAccountUrlCaptor        = ArgumentCaptor.forClass(classOf[String])
      val viewSubcontractorUrlCaptor = ArgumentCaptor.forClass(classOf[String])
      val addSubcontractorUrlCaptor  = ArgumentCaptor.forClass(classOf[String])

      verify(stubView).apply(
        cisAccountUrlCaptor.capture(),
        viewSubcontractorUrlCaptor.capture(),
        addSubcontractorUrlCaptor.capture()
      )(
        any[Request[_]],
        any[Messages]
      )

      cisAccountUrlCaptor.getValue mustBe cisAccountUrl

      viewSubcontractorUrlCaptor.getValue mustBe
        controllers.subcontractors.routes.GetSubcontractorListController
          .onPageLoadForInstance(cisId)
          .url

      addSubcontractorUrlCaptor.getValue mustBe addSubcontractorMultiTabUrl
    }
  }
}
