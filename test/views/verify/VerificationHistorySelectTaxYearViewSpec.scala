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

package views.verify

import base.SpecBase
import forms.verify.TaxYearFormProvider
import models.verify.VerificationTaxYearSelection
import models.verify.VerificationTaxYearSelection.TaxYearPeriod
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import play.api.data.Form
import play.api.i18n.{Messages, MessagesApi, MessagesImpl}
import play.api.mvc.Request
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import views.html.verify.VerificationHistorySelectTaxYearView

class VerificationHistorySelectTaxYearViewSpec extends SpecBase {

  private val view = app.injector.instanceOf[VerificationHistorySelectTaxYearView]

  "VerificationHistorySelectTaxYearView" - {

    "must render the page with correct title, heading and button" in new Setup {

      val doc: Document = Jsoup.parse(html.toString)

      doc.title()             must include(messages("verify.verificationHistorySelectTaxYear.title"))
      doc.select("h1").text() must include(messages("verify.verificationHistorySelectTaxYear.heading"))

      doc.select(".govuk-button").text() must include(messages("site.continue"))
    }

    "must render radio buttons for each tax year" in new Setup {

      val doc: Document = Jsoup.parse(html.toString)

      taxYears.zipWithIndex.foreach { case (year, index) =>
        doc.select(s"input[type=radio][value='${year.startYear}']").size() mustBe 1
        doc.select(s"label[for=value_$index]").text() must include(
          s"${year.startYear} to ${year.startYear + 1}"
        )
      }
    }

    "must render 'all tax years' option" in new Setup {

      val doc: Document = Jsoup.parse(html.toString)

      doc.select("input[type=radio][value=all]").size() mustBe 1

      val labels =
        doc.select("label").eachText().toArray.toList

      labels must contain(
        messages("verify.verificationHistorySelectTaxYear.viewAll")
      )
    }

    "must preserve the CisId in the form action for an instance-scoped journey" in new Setup {
      val instanceId = "90064"
      val doc        = Jsoup.parse(view(form, taxYears, Some(instanceId)).toString)

      doc.select("form").attr("action") mustBe
        controllers.verify.routes.VerificationHistorySelectTaxYearController.onSubmitForInstance(instanceId).url
    }

    "must show error summary when form has errors" in new Setup {

      val errorForm = form.bind(Map("value" -> ""))

      val errorHtml = view(errorForm, taxYears)
      val doc       = Jsoup.parse(errorHtml.toString)

      doc.select(".govuk-error-summary").size() mustBe 1
    }
  }

  trait Setup {
    val taxYears: Seq[TaxYearPeriod] =
      Seq(TaxYearPeriod(2021), TaxYearPeriod(2022), TaxYearPeriod(2023))

    val formProvider                             = new TaxYearFormProvider()
    val form: Form[VerificationTaxYearSelection] = formProvider(taxYears)

    implicit val request: Request[_] = FakeRequest()

    implicit val messages: Messages =
      MessagesImpl(
        play.api.i18n.Lang.defaultLang,
        app.injector.instanceOf[MessagesApi]
      )

    val html: HtmlFormat.Appendable = view(form, taxYears)
  }
}
