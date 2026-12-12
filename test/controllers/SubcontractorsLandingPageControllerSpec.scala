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
import pages.CisIdPage
import config.FrontendAppConfig
import play.api.i18n.Messages
import play.api.mvc.Request
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.SubcontractorsLandingPageView

class SubcontractorsLandingPageControllerSpec extends UnitSpec {

  import org.mockito.ArgumentMatchers.{any, eq => eqTo}
  import org.mockito.Mockito.{verify, when}
  import play.twirl.api.Html

  implicit val appConfig: FrontendAppConfig = mock[FrontendAppConfig]

  private val stubView      = mock[SubcontractorsLandingPageView]
  private val stubContent   = "Subcontractors Landing Page"
  private val cisAccountUrl = "/manage-example"

  private val legacyVerifySubcontractorsUrl =
    "/final-validations/verify-subcontractors"

  private val scopedVerifySubcontractorsUrl =
    s"$legacyVerifySubcontractorsUrl/$cisId"

  private val legacyCheckVerificationResultsUrl =
    "/subcontractor/verify/check-results"

  private val scopedCheckVerificationResultsUrl =
    s"$legacyCheckVerificationResultsUrl/start/$cisId"

  when(appConfig.constructionIndustryOrgAccountUrl)
    .thenReturn(cisAccountUrl)

  when(
    stubView.apply(
      eqTo(cisAccountUrl),
      any[String],
      any[String],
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

    "must return OK and the correct view for a GET" in {
      when(appConfig.multiTabEnabled).thenReturn(false)
      when(appConfig.addSubcontractorUrl(eqTo(cisId))).thenReturn(
        "http://localhost:6998/construction-industry-scheme/subcontractor"
      )

      when(appConfig.cisVerifySubcontractorUrlFor(cisId))
        .thenReturn(legacyVerifySubcontractorsUrl)

      when(appConfig.cisCheckVerificationResultsUrlFor(cisId))
        .thenReturn(legacyCheckVerificationResultsUrl)

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value

      mockControllerComponents.setUserAnswers(Some(userAnswers))

      val result = controllerUnderTest.onPageLoad(cisId)(FakeRequest())

      status(result) mustBe OK
      contentAsString(result) mustEqual stubContent

      verify(stubView).apply(
        eqTo(cisAccountUrl),
        eqTo(controllers.subcontractors.routes.GetSubcontractorListController.onPageLoad().url),
        eqTo(controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoad().url),
        eqTo("http://localhost:6998/construction-industry-scheme/subcontractor"),
        eqTo(legacyVerifySubcontractorsUrl),
        eqTo(legacyCheckVerificationResultsUrl)
      )(
        any[Request[_]],
        any[Messages]
      )
    }

    "must use scoped subcontractor URLs when multi-tab is enabled" in {
      val addUrl =
        s"http://localhost:6998/construction-industry-scheme/subcontractor/add/type-of-subcontractor/start/$cisId"
      when(appConfig.multiTabEnabled).thenReturn(true)
      when(appConfig.addSubcontractorUrl(eqTo(cisId))).thenReturn(addUrl)

      when(appConfig.cisVerifySubcontractorUrlFor(cisId))
        .thenReturn(scopedVerifySubcontractorsUrl)

      when(appConfig.cisCheckVerificationResultsUrlFor(cisId))
        .thenReturn(scopedCheckVerificationResultsUrl)

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value

      mockControllerComponents.setUserAnswers(Some(userAnswers))

      val result = controllerUnderTest.onPageLoad(cisId)(FakeRequest())

      status(result) mustBe OK
      contentAsString(result) mustEqual stubContent

      verify(stubView).apply(
        eqTo(cisAccountUrl),
        eqTo(controllers.subcontractors.routes.GetSubcontractorListController.onPageLoadForInstance(cisId).url),
        eqTo(controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoadForInstance(cisId).url),
        eqTo(addUrl),
        eqTo(scopedVerifySubcontractorsUrl),
        eqTo(scopedCheckVerificationResultsUrl)
      )(
        any[Request[_]],
        any[Messages]
      )
    }
  }
}
