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

package views

import base.SpecBase
import config.FrontendAppConfig
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import play.api.Application
import play.api.i18n.Messages
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import views.html.ReturnsLandingView

class ReturnsLandingViewSpec extends SpecBase {

  "ReturnsLandingView" - {
    "must render the page with the correct html elements" in new Setup {
      val html: HtmlFormat.Appendable =
        view(contractorName, standardReturnLink, nilReturnLink, returnToHomeLink, instanceId)
      val doc: Document               = Jsoup.parse(html.body)

      doc.title             must include(messages("returnsLanding.title"))
      doc.select("h1").text must include(messages("returnsLanding.heading"))

      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.fileMonthlyReturn.h3.link"))
      doc.select("p").text                      must include(messages("returnsLanding.fileMonthlyReturn.p1"))
      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.fileNilReturn.h3.link"))
      doc.select("p").text                      must include(messages("returnsLanding.fileNilReturn.p1"))
      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.viewSubmittedReturns.h3.link"))
      doc.select("p").text                      must include(messages("returnsLanding.viewSubmittedReturns.p1"))
      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.incompleteReturns.h3.link"))
      doc.select("p").text                      must include(messages("returnsLanding.incompleteReturns.p1"))

      doc.select("h2").text                     must include(messages("returnsLanding.aside.h2"))
      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.aside.link1"))
      doc.getElementsByClass("govuk-link").text must include(messages("returnsLanding.aside.link2"))
    }

    "use the scoped submitted-return route when multi-tab is enabled" in new Setup {
      val doc = renderWithMultiTabEnabled(true)

      doc
        .select(
          s"a[href='${controllers.history.routes.SubmittedReturnsChooseTaxYearController.onPageLoadForInstance(instanceId).url}']"
        )
        .size mustBe 1
    }

    "use the legacy submitted-return route when multi-tab is disabled" in new Setup {
      val doc = renderWithMultiTabEnabled(false)

      doc
        .select(
          s"a[href='${controllers.history.routes.SubmittedReturnsChooseTaxYearController.onPageLoad().url}']"
        )
        .size mustBe 1
    }
  }

  trait Setup {
    val app: Application                          = applicationBuilder().build()
    val view: ReturnsLandingView                  =
      app.injector.instanceOf[ReturnsLandingView]
    implicit val request: play.api.mvc.Request[_] = FakeRequest()
    implicit val messages: Messages               = play.api.i18n.MessagesImpl(
      play.api.i18n.Lang.defaultLang,
      app.injector.instanceOf[play.api.i18n.MessagesApi]
    )
    implicit val appConfig: FrontendAppConfig     =
      app.injector.instanceOf[FrontendAppConfig]
    val contractorName                            = "ABC Ltd..."
    val standardReturnLink: String                = appConfig.fileStandardReturnUrl
    val nilReturnLink: String                     = appConfig.fileNilReturnUrl
    val returnToHomeLink                          = "/example"
    val instanceId                                = "instance-123"

    def renderWithMultiTabEnabled(enabled: Boolean): Document = {
      val configuredApp      = applicationBuilder()
        .configure("features.multi-tab-enabled" -> enabled)
        .build()
      val configuredView     = configuredApp.injector.instanceOf[ReturnsLandingView]
      val configuredConfig   = configuredApp.injector.instanceOf[FrontendAppConfig]
      val configuredMessages = play.api.i18n.MessagesImpl(
        play.api.i18n.Lang.defaultLang,
        configuredApp.injector.instanceOf[play.api.i18n.MessagesApi]
      )

      Jsoup.parse(
        configuredView(contractorName, standardReturnLink, nilReturnLink, returnToHomeLink, instanceId)(
          FakeRequest(),
          configuredConfig,
          configuredMessages
        ).body
      )
    }
  }
}
