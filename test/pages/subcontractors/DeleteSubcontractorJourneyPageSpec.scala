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
import models.UserAnswers
import models.subcontractors.DeleteSubcontractorJourneyData
import play.api.libs.json.JsPath

class DeleteSubcontractorJourneyPageSpec extends SpecBase {

  "DeleteSubcontractorJourneyPage" - {

    "must have the correct path" in {
      DeleteSubcontractorJourneyPage.path mustBe
        (JsPath \ "deleteSubcontractorJourney")
    }

    "must allow a value to be set and retrieved" in {

      val journeyData =
        DeleteSubcontractorJourneyData(
          subcontractorName = "Gamma Builders",
          subbieResourceRef = 10L,
          subcontractorCanBeDeleted = true
        )

      val answers =
        UserAnswers(userAnswersId)
          .set(DeleteSubcontractorJourneyPage, journeyData)
          .success
          .value

      answers.get(DeleteSubcontractorJourneyPage) mustBe Some(journeyData)
    }

    "must return None when no value has been set" in {

      val answers = UserAnswers(userAnswersId)

      answers.get(DeleteSubcontractorJourneyPage) mustBe None
    }

    "must overwrite an existing value" in {

      val original =
        DeleteSubcontractorJourneyData(
          subcontractorName = "Gamma Builders",
          subbieResourceRef = 10L,
          subcontractorCanBeDeleted = true
        )

      val updated =
        DeleteSubcontractorJourneyData(
          subcontractorName = "Delta Group",
          subbieResourceRef = 20L,
          subcontractorCanBeDeleted = false
        )

      val answers =
        UserAnswers(userAnswersId)
          .set(DeleteSubcontractorJourneyPage, original)
          .success
          .value
          .set(DeleteSubcontractorJourneyPage, updated)
          .success
          .value

      answers.get(DeleteSubcontractorJourneyPage) mustBe Some(updated)
    }

    "scoped delete subcontractor journey page" - {

      val instanceId             = "123"
      val otherInstanceId        = "456"
      val subbieResourceRef      = 10L
      val otherSubbieResourceRef = 20L

      val page =
        DeleteSubcontractorJourneyPage(instanceId, subbieResourceRef)

      val otherContractorPage =
        DeleteSubcontractorJourneyPage(otherInstanceId, subbieResourceRef)

      val otherSubcontractorPage =
        DeleteSubcontractorJourneyPage(instanceId, otherSubbieResourceRef)

      val journeyData =
        DeleteSubcontractorJourneyData(
          subcontractorName = "Gamma Builders",
          subbieResourceRef = subbieResourceRef,
          subcontractorCanBeDeleted = true
        )

      val otherContractorJourney =
        journeyData.copy(subcontractorName = "Other Contractor Builders")

      val otherSubcontractorJourney =
        journeyData.copy(
          subcontractorName = "Delta Group",
          subbieResourceRef = otherSubbieResourceRef
        )

      "must have the correct scoped path" in {
        page.path mustBe
          (JsPath \ "deleteSubcontractorJourneys" \ instanceId \ subbieResourceRef.toString)
      }

      "must allow a scoped value to be set and retrieved independently of other journeys" in {

        val answers =
          UserAnswers(userAnswersId)
            .set(page, journeyData)
            .success
            .value

        answers.get(page) mustBe Some(journeyData)
        answers.get(otherContractorPage) mustBe None
        answers.get(otherSubcontractorPage) mustBe None
        answers.get(DeleteSubcontractorJourneyPage) mustBe None
      }

      "must overwrite and remove a scoped journey without affecting other journeys" in {

        val answers =
          UserAnswers(userAnswersId)
            .set(page, journeyData)
            .success
            .value
            .set(otherContractorPage, otherContractorJourney)
            .success
            .value
            .set(otherSubcontractorPage, otherSubcontractorJourney)
            .success
            .value
            .set(DeleteSubcontractorJourneyPage, journeyData)
            .success
            .value

        val updatedJourney =
          journeyData.copy(subcontractorCanBeDeleted = false)

        val updatedAnswers =
          answers.set(page, updatedJourney).success.value

        updatedAnswers.get(page) mustBe Some(updatedJourney)
        updatedAnswers.get(otherContractorPage) mustBe Some(otherContractorJourney)
        updatedAnswers.get(otherSubcontractorPage) mustBe Some(otherSubcontractorJourney)
        updatedAnswers.get(DeleteSubcontractorJourneyPage) mustBe Some(journeyData)

        val removedAnswers =
          updatedAnswers.remove(page).success.value

        removedAnswers.get(page) mustBe None
        removedAnswers.get(otherContractorPage) mustBe Some(otherContractorJourney)
        removedAnswers.get(otherSubcontractorPage) mustBe Some(otherSubcontractorJourney)
        removedAnswers.get(DeleteSubcontractorJourneyPage) mustBe Some(journeyData)
      }
    }
  }
}
