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

package pages.subcontractors

import base.SpecBase
import models.response.GetSubcontractorListResponse
import play.api.libs.json.JsPath

class SubcontractorListPageSpec extends SpecBase {

  "SubcontractorListPage" - {

    "must have the expected path" in {
      SubcontractorListPage.path mustEqual (JsPath \ "subcontractorList")
    }

    "must have the expected name" in {
      SubcontractorListPage.toString mustEqual "subcontractorList"
    }

    "must serialise and deserialise a subcontractor list response" in {
      val response =
        GetSubcontractorListResponse(
          subcontractors = Seq.empty
        )

      val json =
        SubcontractorListPage.format.writes(response)

      SubcontractorListPage.format.reads(json).get mustEqual response
    }

    "scoped subcontractor list page" - {

      val instanceId      = "123"
      val otherInstanceId = "456"

      val page      = SubcontractorListPage(instanceId)
      val otherPage = SubcontractorListPage(otherInstanceId)

      val response = GetSubcontractorListResponse(Seq.empty)

      "must have the expected scoped path" in {
        page.path mustEqual (JsPath \ "subcontractorLists" \ instanceId)

        otherPage.path mustEqual (JsPath \ "subcontractorLists" \ otherInstanceId)
      }

      "must have the expected scoped name" in {
        page.toString mustEqual "subcontractorLists"
      }

      "must serialise and deserialise a scoped subcontractor list response" in {
        val json = page.format.writes(response)

        page.format.reads(json).get mustEqual response
      }

      "must store and remove subcontractor lists independently of other contractors and the legacy page" in {
        val userAnswers =
          emptyUserAnswers
            .set(page, response)
            .success
            .value

        userAnswers.get(page) mustBe Some(response)
        userAnswers.get(otherPage) mustBe None
        userAnswers.get(SubcontractorListPage) mustBe None

        val updatedAnswers =
          userAnswers
            .set(otherPage, response)
            .success
            .value
            .set(SubcontractorListPage, response)
            .success
            .value

        updatedAnswers.get(page) mustBe Some(response)
        updatedAnswers.get(otherPage) mustBe Some(response)
        updatedAnswers.get(SubcontractorListPage) mustBe Some(response)

        val removedAnswers =
          updatedAnswers.remove(page).success.value

        removedAnswers.get(page) mustBe None
        removedAnswers.get(otherPage) mustBe Some(response)
        removedAnswers.get(SubcontractorListPage) mustBe Some(response)
      }
    }
  }
}
