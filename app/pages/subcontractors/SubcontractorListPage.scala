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

import models.response.GetSubcontractorListResponse
import pages.QuestionPage
import play.api.libs.json.Format
import play.api.libs.json.JsPath

case class SubcontractorListPage(instanceId: String) extends QuestionPage[GetSubcontractorListResponse] {

  override def path: JsPath = JsPath \ "subcontractorLists" \ instanceId

  override def toString: String = "subcontractorLists"

  implicit val format: Format[GetSubcontractorListResponse] = GetSubcontractorListResponse.format
}

case object SubcontractorListPage extends QuestionPage[GetSubcontractorListResponse] {

  override def path: JsPath =
    JsPath \ "subcontractorList"

  override def toString: String =
    "subcontractorList"

  implicit val format: Format[GetSubcontractorListResponse] =
    GetSubcontractorListResponse.format
}
