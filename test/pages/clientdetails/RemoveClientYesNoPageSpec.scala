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

package pages.clientdetails

import base.SpecBase
import play.api.libs.json.{JsPath, Json}

class RemoveClientYesNoPageSpec extends SpecBase {

  "RemoveClientYesNoPage" - {

    "have the correct path" in {
      RemoveClientYesNoPage("client-123").path mustBe
        (JsPath \ "clientdetails" \ "removeClientById" \ "client-123")
    }

    "have the correct toString" in {
      RemoveClientYesNoPage("client-123").toString mustBe "removeClient"
    }

    "keep answers for separate clients independent" in {
      val answers = emptyUserAnswers
        .set(RemoveClientYesNoPage("client-123"), true)
        .success
        .value
        .set(RemoveClientYesNoPage("client-456"), false)
        .success
        .value

      answers.get(RemoveClientYesNoPage("client-123")) mustBe Some(true)
      answers.get(RemoveClientYesNoPage("client-456")) mustBe Some(false)
    }

    "allow scoped answers to be stored when a legacy confirmation answer exists" in {
      val legacyAnswers = emptyUserAnswers.copy(
        data = Json.obj(
          "clientdetails" -> Json.obj(
            "removeClient" -> true
          )
        )
      )

      legacyAnswers.get(RemoveClientYesNoPage("client-123")) mustBe None

      val answers = legacyAnswers
        .set(RemoveClientYesNoPage("client-123"), false)
        .success
        .value

      answers.get(RemoveClientYesNoPage("client-123")) mustBe Some(false)
      (answers.data \ "clientdetails" \ "removeClient").as[Boolean] mustBe true
    }
  }
}
