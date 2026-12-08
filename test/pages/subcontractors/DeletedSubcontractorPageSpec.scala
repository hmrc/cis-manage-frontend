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
import play.api.libs.json.JsPath

class DeletedSubcontractorPageSpec extends SpecBase {

  "DeletedSubcontractorPage" - {

    "must have the correct path" in {
      DeletedSubcontractorPage.path mustBe JsPath \ "deletedSubcontractorName"
    }

    "must have the correct toString value" in {
      DeletedSubcontractorPage.toString mustBe "deletedSubcontractorName"
    }

    "must be able to store and retrieve deleted subcontractor name from UserAnswers" in {
      val subcontractorName = "ABC Contractors"

      val userAnswers =
        emptyUserAnswers
          .set(DeletedSubcontractorPage, subcontractorName)
          .success
          .value

      userAnswers.get(DeletedSubcontractorPage) mustBe Some(subcontractorName)
    }

    "must be able to remove deleted subcontractor name from UserAnswers" in {
      val subcontractorName = "ABC Contractors"

      val userAnswers =
        emptyUserAnswers
          .set(DeletedSubcontractorPage, subcontractorName)
          .success
          .value

      val updatedAnswers =
        userAnswers
          .remove(DeletedSubcontractorPage)
          .success
          .value

      updatedAnswers.get(DeletedSubcontractorPage) mustBe None
    }

    "scoped deleted subcontractor page" - {

      val instanceId             = "123"
      val otherInstanceId        = "456"
      val subbieResourceRef      = 10L
      val otherSubbieResourceRef = 20L

      val page =
        DeletedSubcontractorPage(instanceId, subbieResourceRef)

      val otherContractorPage =
        DeletedSubcontractorPage(otherInstanceId, subbieResourceRef)

      val otherSubcontractorPage =
        DeletedSubcontractorPage(instanceId, otherSubbieResourceRef)

      "must have the correct scoped path" in {
        page.path mustBe
          (JsPath \ "deletedSubcontractorNames" \ instanceId \ subbieResourceRef.toString)
      }

      "must have the correct scoped toString value" in {
        page.toString mustBe "deletedSubcontractorNames"
      }

      "must store, overwrite and remove scoped deleted subcontractor names independently" in {

        val userAnswers =
          emptyUserAnswers
            .set(page, "ABC Contractors")
            .success
            .value

        userAnswers.get(page) mustBe Some("ABC Contractors")
        userAnswers.get(otherContractorPage) mustBe None
        userAnswers.get(otherSubcontractorPage) mustBe None
        userAnswers.get(DeletedSubcontractorPage) mustBe None

        val updatedAnswers =
          userAnswers
            .set(otherContractorPage, "Gamma Builders")
            .success
            .value
            .set(otherSubcontractorPage, "Delta Group")
            .success
            .value
            .set(DeletedSubcontractorPage, "Legacy Contractors")
            .success
            .value
            .set(page, "Updated ABC Contractors")
            .success
            .value

        updatedAnswers.get(page) mustBe Some("Updated ABC Contractors")
        updatedAnswers.get(otherContractorPage) mustBe Some("Gamma Builders")
        updatedAnswers.get(otherSubcontractorPage) mustBe Some("Delta Group")
        updatedAnswers.get(DeletedSubcontractorPage) mustBe Some("Legacy Contractors")

        val removedAnswers =
          updatedAnswers.remove(page).success.value

        removedAnswers.get(page) mustBe None
        removedAnswers.get(otherContractorPage) mustBe Some("Gamma Builders")
        removedAnswers.get(otherSubcontractorPage) mustBe Some("Delta Group")
        removedAnswers.get(DeletedSubcontractorPage) mustBe Some("Legacy Contractors")
      }
    }
  }
}
