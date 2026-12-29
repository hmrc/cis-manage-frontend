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

package services

import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.i18n.Messages
import play.api.test.FakeRequest
import play.api.test.Helpers.stubMessagesApi
import viewmodels.agent.{ClientListViewModel, ClientStatus}

class PaginationServiceSpec extends AnyWordSpec with Matchers {

  private val service             = new PaginationService()
  private val baseUrl             = "/test-url"
  implicit val messages: Messages = stubMessagesApi().preferred(FakeRequest())

  private def createClient(id: String, name: String): ClientListViewModel =
    ClientListViewModel(
      uniqueId = id,
      clientName = name,
      employerReference = s"123/AB$id",
      clientReference = s"REF-$id",
      clientStatus = ClientStatus.Active
    )

  "PaginationService.paginateClientList" should {

    "return empty pagination when there are no clients" in {
      val result = service.paginateClientList(Seq.empty, 1, baseUrl, None, None)

      result.paginatedData mustBe empty
      result.totalRecords mustBe 0
      result.currentPage mustBe 1
      result.totalPages mustBe 0
      result.paginationViewModel.items mustBe empty
      result.paginationViewModel.previous mustBe None
      result.paginationViewModel.next mustBe None
    }

    "return empty pagination when there are 10 or fewer clients" in {
      val clients = (1 to 10).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 1, baseUrl, None, None)

      result.paginatedData mustBe clients
      result.totalRecords mustBe 10
      result.currentPage mustBe 1
      result.totalPages mustBe 1
      result.paginationViewModel.items mustBe empty
      result.paginationViewModel.previous mustBe None
      result.paginationViewModel.next mustBe None
    }

    "paginate 11 clients into 2 pages" in {
      val clients = (1 to 11).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 1, baseUrl, None, None)

      result.paginatedData.length mustBe 10
      result.totalRecords mustBe 11
      result.currentPage mustBe 1
      result.totalPages mustBe 2
      result.paginationViewModel.items.length mustBe 2
      result.paginationViewModel.previous mustBe None
      result.paginationViewModel.next.isDefined mustBe true
    }

    "return correct page for page 2" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, None, None)

      result.paginatedData.length mustBe 10
      result.paginatedData.head.uniqueId mustBe "11"
      result.totalRecords mustBe 25
      result.currentPage mustBe 2
      result.totalPages mustBe 3
      result.paginationViewModel.previous.isDefined mustBe true
      result.paginationViewModel.next.isDefined mustBe true
    }

    "return last page correctly when not full" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 3, baseUrl, None, None)

      result.paginatedData.length mustBe 5
      result.paginatedData.head.uniqueId mustBe "21"
      result.totalRecords mustBe 25
      result.currentPage mustBe 3
      result.totalPages mustBe 3
      result.paginationViewModel.previous.isDefined mustBe true
      result.paginationViewModel.next mustBe None
    }

    "validate and clamp currentPage to valid range" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))

      val resultPage0 = service.paginateClientList(clients, 0, baseUrl, None, None)
      resultPage0.currentPage mustBe 1

      val resultPageNegative = service.paginateClientList(clients, -5, baseUrl, None, None)
      resultPageNegative.currentPage mustBe 1

      val resultPageTooHigh = service.paginateClientList(clients, 100, baseUrl, None, None)
      resultPageTooHigh.currentPage mustBe 3
    }

    "generate correct pagination items for first page" in {
      val clients = (1 to 50).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 1, baseUrl, None, None)

      result.paginationViewModel.items.head.number mustBe "1"
      result.paginationViewModel.items.head.current mustBe true
      result.paginationViewModel.previous mustBe None
      result.paginationViewModel.next.isDefined mustBe true
    }

    "generate correct pagination items for middle page" in {
      val clients = (1 to 50).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 3, baseUrl, None, None)

      result.paginationViewModel.items.exists(_.current) mustBe true
      result.paginationViewModel.previous.isDefined mustBe true
      result.paginationViewModel.next.isDefined mustBe true
    }

    "generate correct pagination items for last page" in {
      val clients = (1 to 50).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 5, baseUrl, None, None)

      result.paginationViewModel.items.last.number mustBe "5"
      result.paginationViewModel.items.last.current mustBe true
      result.paginationViewModel.previous.isDefined mustBe true
      result.paginationViewModel.next mustBe None
    }

    "generate correct URLs with page query parameter" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, None, None)

      result.paginationViewModel.previous.get.href mustBe s"$baseUrl?page=1"
      result.paginationViewModel.next.get.href mustBe s"$baseUrl?page=3"
      result.paginationViewModel.items.head.href mustBe s"$baseUrl?page=1"
    }

    "include sortBy and sortOrder in pagination URLs when provided" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, Some("clientName"), Some("ascending"))

      result.paginationViewModel.previous.get.href mustBe s"$baseUrl?page=1&sortBy=clientName&sortOrder=ascending"
      result.paginationViewModel.next.get.href mustBe s"$baseUrl?page=3&sortBy=clientName&sortOrder=ascending"
      result.paginationViewModel.items.head.href mustBe s"$baseUrl?page=1&sortBy=clientName&sortOrder=ascending"
    }

    "include only sortBy in URLs when sortOrder is not provided" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, Some("employerReference"), None)

      result.paginationViewModel.previous.get.href mustBe s"$baseUrl?page=1&sortBy=employerReference"
      result.paginationViewModel.next.get.href mustBe s"$baseUrl?page=3&sortBy=employerReference"
    }

    "preserve sort parameters across all pagination links" in {
      val clients = (1 to 50).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 3, baseUrl, Some("clientReference"), Some("descending"))

      result.paginationViewModel.items.foreach { item =>
        if (!item.ellipsis) {
          item.href must include("sortBy=clientReference")
          item.href must include("sortOrder=descending")
        }
      }
      result.paginationViewModel.previous.get.href must include("sortBy=clientReference")
      result.paginationViewModel.previous.get.href must include("sortOrder=descending")
      result.paginationViewModel.next.get.href     must include("sortBy=clientReference")
      result.paginationViewModel.next.get.href     must include("sortOrder=descending")
    }

    "handle 100 clients correctly" in {
      val clients = (1 to 100).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 1, baseUrl, None, None)

      result.totalRecords mustBe 100
      result.totalPages mustBe 10
      result.paginatedData.length mustBe 10
      result.paginationViewModel.items.nonEmpty mustBe true
      result.paginationViewModel.items.exists(_.current) mustBe true
    }

    "allow the previous pagination link to use the default accessible label" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, None, None)

      val previous = result.paginationViewModel.previous.get

      previous.text mustBe None
      previous.html mustBe None
      previous.labelText mustBe None
      previous.attributes.contains("aria-label") mustBe false
    }

    "allow the next pagination link to use the default accessible label" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, None, None)

      val next = result.paginationViewModel.next.get

      next.text mustBe None
      next.html mustBe None
      next.labelText mustBe None
      next.attributes.contains("aria-label") mustBe false
    }

    "set visually hidden text for pagination page items" in {
      val clients = (1 to 25).map(i => createClient(s"$i", s"Client $i"))
      val result  = service.paginateClientList(clients, 2, baseUrl, None, None)

      result.paginationViewModel.items
        .filterNot(_.ellipsis)
        .foreach { item =>
          item.visuallyHiddenText mustBe Some("site.pagination.goToPage")
        }
    }
  }
}
