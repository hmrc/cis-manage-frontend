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

package views.subcontractors

import base.SpecBase
import forms.subcontractors.SubcontractorsListFormProvider
import models.{Mode, NormalMode}
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.scalatest.matchers.must.Matchers
import play.api.Application
import play.api.i18n.{Lang, Messages, MessagesApi, MessagesImpl}
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import viewmodels.govuk.PaginationFluency._
import viewmodels.subcontractors.{SubcontractorsListData, SubcontractorsListRow}
import views.html.subcontractors.SubcontractorsListView

class SubcontractorsListViewSpec extends SpecBase with Matchers {

  "SubcontractorsListView" - {

    "must render title, headings, hint, search field, filters, table, pagination and back link" in new Setup {

      val html: HtmlFormat.Appendable =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc: Document = Jsoup.parse(html.body)

      doc.title must include(messages("subcontractors.subcontractorsList.title"))
      doc.title must include(messages("site.pagination.pageTitle", 1, 2))

      doc.select("h1").text mustBe messages("subcontractors.subcontractorsList.heading")

      doc.select(".govuk-heading-m").first.text.trim mustBe
        messages("subcontractors.subcontractorsList.h2")

      doc.select(".govuk-hint").text mustBe messages("subcontractors.subcontractorsList.hint")

      doc.select("input[name=searchTerm]").size() mustBe 1

      doc.select("select[name=verificationStatus]").size() mustBe 1

      doc.select("select[name=taxTreatment]").size() mustBe 1

      doc.select("button.govuk-button").first.text.trim mustBe
        messages("subcontractors.subcontractorsList.searchAndFilter")

      val clearFiltersLink =
        doc.select(
          s"a[href='${controllers.subcontractors.routes.SubcontractorsListController.onPageLoad(instanceId, mode).url}']"
        )

      clearFiltersLink.size() mustBe 1
      clearFiltersLink.text() mustBe messages("subcontractors.subcontractorsList.clearFilters")

      doc.select("#subcontractors-table tbody tr").size() mustBe rows.size

      doc.select(".govuk-pagination").size() mustBe 1

      val backLink =
        doc.select(s"a[href='${controllers.routes.SubcontractorsLandingPageController.onPageLoad(instanceId).url}']")

      backLink.size() mustBe 1
      backLink.text() mustBe messages("subcontractors.subcontractorsList.manage")

      doc.body().text() must include(messages("site.backTo"))

      val submitUrl =
        controllers.subcontractors.routes.SubcontractorsListController.onSubmit(instanceId, mode).url

      doc.select(s"form[action='$submitUrl']").size() mustBe 1

      doc.select("#subcontractors-table").attr("data-sort-url") mustBe
        controllers.subcontractors.routes.SubcontractorsListController.onPageLoad(instanceId, mode).url
    }

    "must render showing results text when pagination exists" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.text must include(
        messages(
          "subcontractors.subcontractorsList.showingResults",
          1,
          rows.size,
          rows.size
        )
      )
    }

    "must render subcontractor name links with visually hidden text" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      val nameLinks =
        doc.select("#subcontractors-table tbody tr td:first-child a.govuk-link")

      nameLinks.size() mustBe rows.size

      rows.zipWithIndex.foreach { case (row, index) =>
        val link = nameLinks.get(index)

        link.attr("href") mustBe row.amendUrl

        link.ownText().trim mustBe row.name

        link
          .select(".govuk-visually-hidden")
          .text()
          .trim mustBe
          messages(
            "subcontractors.subcontractorsList.showDetailsFor",
            row.name
          )
      }
    }

    "must NOT render showing results text when pagination is empty" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          PaginationViewModel(),
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.text must not include
        messages(
          "subcontractors.subcontractorsList.showingResults",
          1,
          rows.size,
          rows.size
        )

    }

    "must render pagination when items exist" in new Setup {

      val paginationWithItems =
        PaginationViewModel(
          items = Seq(
            PaginationItemViewModel("1", "").withCurrent(true),
            PaginationItemViewModel("2", "")
          ),
          next = Some(PaginationLinkViewModel("").withText("site.pagination.next"))
        )

      val html =
        view(
          form,
          mode,
          rows,
          paginationWithItems,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.select(".govuk-pagination").size() mustBe 1
    }

    "must include the current page number in the title when there are multiple pages" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 4,
          totalPages = 7,
          startIndex = 31,
          totalCount = 70,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.title mustBe
        s"${messages("subcontractors.subcontractorsList.title")} ${messages("site.pagination.pageTitle", 4, 7)} - ${messages("service.name")} - ${messages("site.govuk")}"
    }

    "must not include a page number in the title when there is only one page" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          PaginationViewModel(),
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.title mustBe
        s"${messages("subcontractors.subcontractorsList.title")} - ${messages("service.name")} - ${messages("site.govuk")}"
      doc.title must not include messages("site.pagination.pageTitle", 1, 1)
    }

    "must render error summary when form has errors" in new Setup {

      val formWithError =
        form.withError("searchTerm", "error.required")

      val html =
        view(
          formWithError,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.select(".govuk-error-summary").size() mustBe 1
    }

    "must prepopulate search term and selected filters" in new Setup {

      val html =
        view(
          form.fill("Alan"),
          mode,
          rows,
          pagination,
          page = 2,
          totalPages = 4,
          startIndex = 9,
          totalCount = 20,
          instanceId = instanceId,
          searchTerm = "Alan",
          verificationStatus = "verified",
          taxTreatment = "gross",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.select("input[name=searchTerm]").attr("value") mustBe "Alan"
      doc.select("select[name=verificationStatus] option[selected]").attr("value") mustBe "verified"
      doc.select("select[name=taxTreatment] option[selected]").attr("value") mustBe "gross"
    }

    "must render delete links for each subcontractor" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      val deleteLinks =
        doc.select("#subcontractors-table tbody tr td:last-child a.govuk-link")

      deleteLinks.size() mustBe rows.size

      rows.zipWithIndex.foreach { case (row, index) =>
        val deleteLink = deleteLinks.get(index)

        deleteLink.attr("href") mustBe
          controllers.subcontractors.routes.GetSubcontractorForDeleteController
            .onPageLoad(row.subbieResourceRef)
            .url

        deleteLink.ownText().trim mustBe
          messages("subcontractors.subcontractorsList.delete")

        deleteLink
          .select(".govuk-visually-hidden")
          .text()
          .trim mustBe row.name
      }
    }

    "must display translated no name provided when name is empty" in new Setup {

      val rowWithNoName =
        rows.head.copy(name = "")

      val html =
        view(
          form,
          mode,
          Seq(rowWithNoName),
          pagination,
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = 1,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.text must include(
        messages("subcontractors.subcontractorsList.noNameProvided")
      )
    }

    "must display unknown when verification number is empty" in new Setup {

      val row =
        rows.head.copy(verificationNumber = "")

      val html =
        view(
          form,
          mode,
          Seq(row),
          pagination,
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = 1,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.text must include(
        messages("site.unknown")
      )
    }

    "must display unknown when date added is empty" in new Setup {

      val row =
        rows.head.copy(dateAdded = "")

      val html =
        view(
          form,
          mode,
          Seq(row),
          pagination,
          page = 1,
          totalPages = 1,
          startIndex = 1,
          totalCount = 1,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = false
        )

      val doc = Jsoup.parse(html.body)

      doc.text must include(
        messages("site.unknown")
      )
    }

    "must render scoped form action, clear filters link, sort URL and back link" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 2,
          totalPages = 4,
          startIndex = 9,
          totalCount = 20,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = true
        )

      val doc = Jsoup.parse(html.body)

      val scopedListUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onPageLoadForInstance(instanceId, mode)
          .url

      val scopedSubmitUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onSubmitForInstance(instanceId, mode, 2)
          .url

      val legacyListUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onPageLoad(instanceId, mode)
          .url

      val legacySubmitUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onSubmit(instanceId, mode, 2)
          .url

      doc.select(s"form[action='$scopedSubmitUrl']").size() mustBe 1
      doc.select(s"form[action='$legacySubmitUrl']").size() mustBe 0

      val clearFiltersLink =
        doc.select(s"a[href='$scopedListUrl']")

      clearFiltersLink.size() mustBe 1
      clearFiltersLink.text() mustBe messages("subcontractors.subcontractorsList.clearFilters")

      doc.select(s"a[href='$legacyListUrl']").size() mustBe 0

      doc.select("#subcontractors-table").attr("data-sort-url") mustBe scopedListUrl

      val backLink =
        doc.select(s"a[href='${controllers.routes.SubcontractorsLandingPageController.onPageLoad(instanceId).url}']")

      backLink.size() mustBe 1
      backLink.text() mustBe messages("subcontractors.subcontractorsList.manage")
    }

    "must render scoped delete links for each subcontractor" in new Setup {

      val html =
        view(
          form,
          mode,
          rows,
          pagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = rows.size,
          instanceId = instanceId,
          searchTerm = "",
          verificationStatus = "all",
          taxTreatment = "all",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = true
        )

      val doc = Jsoup.parse(html.body)

      val deleteLinks =
        doc.select("#subcontractors-table tbody tr td:last-child a.govuk-link")

      deleteLinks.size() mustBe rows.size

      rows.zipWithIndex.foreach { case (row, index) =>
        val deleteLink = deleteLinks.get(index)

        deleteLink.attr("href") mustBe
          controllers.subcontractors.routes.GetSubcontractorForDeleteController
            .onPageLoadForInstance(instanceId, row.subbieResourceRef)
            .url

        val legacyDeleteUrl =
          controllers.subcontractors.routes.GetSubcontractorForDeleteController
            .onPageLoad(row.subbieResourceRef)
            .url

        deleteLink.attr("href") must not be legacyDeleteUrl

        deleteLink.ownText().trim mustBe
          messages("subcontractors.subcontractorsList.delete")

        deleteLink
          .select(".govuk-visually-hidden")
          .text()
          .trim mustBe row.name
      }
    }

    "must render scoped pagination links with filters preserved" in new Setup {

      val firstPageUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onPageLoadForInstance(instanceId, mode)
          .url + "?searchTerm=Alan&verificationStatus=verified&taxTreatment=gross"

      val secondPageUrl =
        controllers.subcontractors.routes.SubcontractorsListController
          .onPageLoadForInstance(instanceId, mode, 2)
          .url + "&searchTerm=Alan&verificationStatus=verified&taxTreatment=gross"

      val scopedPagination =
        PaginationViewModel(
          items = Seq(
            PaginationItemViewModel("1", firstPageUrl).withCurrent(true),
            PaginationItemViewModel("2", secondPageUrl)
          ),
          next = Some(
            PaginationLinkViewModel(secondPageUrl).withText("site.pagination.next")
          )
        )

      val html =
        view(
          form.fill("Alan"),
          mode,
          rows,
          scopedPagination,
          page = 1,
          totalPages = 2,
          startIndex = 1,
          totalCount = 12,
          instanceId = instanceId,
          searchTerm = "Alan",
          verificationStatus = "verified",
          taxTreatment = "gross",
          sortBy = "name",
          sortOrder = "ascending",
          useScopedRoutes = true
        )

      val doc = Jsoup.parse(html.body)

      doc.select(".govuk-pagination").size() mustBe 1

      val pageLinks =
        doc.select(".govuk-pagination__list a")

      pageLinks.size() mustBe 2

      pageLinks.get(0).attr("href") mustBe firstPageUrl
      pageLinks.get(1).attr("href") mustBe secondPageUrl

      doc.select(".govuk-pagination__next a").attr("href") mustBe secondPageUrl
    }
  }

  trait Setup {

    val app: Application = applicationBuilder().build()

    implicit val request: FakeRequest[_] =
      FakeRequest()

    implicit val messages: Messages =
      MessagesImpl(Lang.defaultLang, app.injector.instanceOf[MessagesApi])

    val view: SubcontractorsListView =
      app.injector.instanceOf[SubcontractorsListView]

    val form =
      new SubcontractorsListFormProvider()()

    val rows: Seq[SubcontractorsListRow] =
      SubcontractorsListData.rows.take(6)

    val pagination: PaginationViewModel =
      PaginationViewModel(
        items = Seq(
          PaginationItemViewModel("1", "").withCurrent(true),
          PaginationItemViewModel("2", "")
        ),
        next = Some(PaginationLinkViewModel("").withText("site.pagination.next"))
      )

    val mode: Mode = NormalMode

    val instanceId: String = "test-instance-id"
  }
}
