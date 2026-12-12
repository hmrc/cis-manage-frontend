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

package views

import base.SpecBase
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import play.api.Application
import play.api.i18n.Messages
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import views.html.SubcontractorsLandingPageView

class SubcontractorsLandingPageViewSpec extends SpecBase {

  "SubcontractorsLandingPageView" - {

    "must render the correct title, heading, paragraphs and links" in new Setup {
      val cisAccountUrl = "/manage-example"

      val viewSubcontractorsUrl =
        controllers.subcontractors.routes.GetSubcontractorListController.onPageLoad().url

      val addSubcontractorUrl =
        app.injector.instanceOf[config.FrontendAppConfig].cisTypeOfSubcontractorUrl

      val verifySubcontractorsUrl =
        app.injector.instanceOf[config.FrontendAppConfig].cisVerifySubcontractorUrl

      val checkVerificationResultsUrl =
        app.injector.instanceOf[config.FrontendAppConfig].cisCheckVerificationResultsUrl

      val html: HtmlFormat.Appendable =
        view(
          cisAccountUrl,
          viewSubcontractorsUrl,
          "",
          addSubcontractorUrl,
          verifySubcontractorsUrl,
          checkVerificationResultsUrl
        )

      val doc: Document = Jsoup.parse(html.body)

      doc.title                                 must include(messages("subcontractorsLandingPage.title"))
      doc.select("h1").text                     must include(messages("subcontractorsLandingPage.heading"))
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.p1"))
      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.hint.link"))
      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.addSubcontractors"))
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.addSubcontractors.p1"))
      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.verifySubcontractors"))
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.verifySubcontractors.p1"))
      doc.select("a#add-new-subcontractor").attr("href") mustEqual addSubcontractorUrl
      doc.select("a#verify-subcontractors").attr("href") mustEqual verifySubcontractorsUrl

      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.viewSubcontractors"))
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.viewSubcontractors.p1"))
      doc.select("a#view-your-subcontractors").attr("href") mustEqual viewSubcontractorsUrl

      doc.getElementsByClass("govuk-link").text must include(
        messages("subcontractorsLandingPage.viewVerificationHistory")
      )
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.viewVerificationHistory.p1"))
      doc.select("a#review-your-verification-history").attr("href") mustEqual
        controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoad().url

      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.checkResults"))
      doc.select("p").text                      must include(messages("subcontractorsLandingPage.checkResults.p1"))
      doc.select("a#check-results").attr("href") mustEqual checkVerificationResultsUrl

      doc.select("h2").text must include(messages("subcontractorsLandingPage.aside.h2"))

      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.aside.link1"))
      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.aside.link2"))
      doc.getElementsByClass("govuk-link").text must include(messages("subcontractorsLandingPage.aside.link3"))
    }

    "must render the scoped subcontractor links" in new Setup {
      val cisAccountUrl = "/manage-example"
      val instanceId    = "90063"

      val viewSubcontractorsUrl = controllers.subcontractors.routes.GetSubcontractorListController
        .onPageLoadForInstance(instanceId)
        .url

      val verificationHistoryUrl =
        controllers.verify.routes.VerificationHistorySelectTaxYearController.onPageLoadForInstance(instanceId).url
      val addSubcontractorUrl    =
        s"http://localhost:6998/construction-industry-scheme/subcontractor/add/type-of-subcontractor/start/$instanceId"

      val verifySubcontractorsUrl =
        s"${app.injector.instanceOf[config.FrontendAppConfig].cisVerifySubcontractorUrl}/$instanceId"

      val checkVerificationResultsUrl =
        s"${app.injector.instanceOf[config.FrontendAppConfig].cisCheckVerificationResultsUrl}/start/$instanceId"

      val html: HtmlFormat.Appendable =
        view(
          cisAccountUrl,
          viewSubcontractorsUrl,
          verificationHistoryUrl,
          addSubcontractorUrl,
          verifySubcontractorsUrl,
          checkVerificationResultsUrl
        )

      val doc: Document = Jsoup.parse(html.body)

      doc.select("a#add-new-subcontractor").attr("href") mustEqual addSubcontractorUrl
      doc.select("a#view-your-subcontractors").attr("href") mustEqual viewSubcontractorsUrl
      doc.select("a#review-your-verification-history").attr("href") mustEqual verificationHistoryUrl
      doc.select("a#verify-subcontractors").attr("href") mustEqual verifySubcontractorsUrl
      doc.select("a#check-results").attr("href") mustEqual checkVerificationResultsUrl
    }
  }

  trait Setup {
    val app: Application                          = applicationBuilder().build()
    val view: SubcontractorsLandingPageView       =
      app.injector.instanceOf[SubcontractorsLandingPageView]
    implicit val request: play.api.mvc.Request[_] = FakeRequest()
    implicit val messages: Messages               = play.api.i18n.MessagesImpl(
      play.api.i18n.Lang.defaultLang,
      app.injector.instanceOf[play.api.i18n.MessagesApi]
    )
  }
}
