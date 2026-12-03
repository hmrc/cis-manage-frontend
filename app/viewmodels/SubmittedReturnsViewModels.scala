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

package viewmodels

case class SubmittedReturnsPageViewModel(
  taxYears: Seq[TaxYearHistoryViewModel],
  selectedTaxYear: Option[String],
  showReturnToTaxYearsLink: Boolean = false,
  instanceId: Option[String] = None
) {
  val showTaxYearHeadings: Boolean = taxYears.size > 1
}

case class TaxYearHistoryViewModel(
  fromYear: Int,
  toYear: Int,
  rows: Seq[SubmittedReturnsRowViewModel]
)

case class SubmittedReturnsRowViewModel(
  returnPeriodEnd: String,
  returnType: ReturnTypeViewModel,
  dateSubmitted: String,
  monthlyReturn: LinkViewModel,
  submissionReceipt: StatusViewModel,
  status: StatusViewModel
)

case class LinkViewModel(
  url: String,
  hiddenText: String
)

import play.api.libs.json.{Format, JsError, JsString, JsSuccess, Reads, Writes}

sealed trait StatusViewModel

object StatusViewModel {
  case object InProgress extends StatusViewModel
  case object AwaitingConfirmation extends StatusViewModel
  case object Unsuccessful extends StatusViewModel
  case class Text(messageKey: String) extends StatusViewModel
  case class Link(link: LinkViewModel, textKey: String, hiddenTextKey: String) extends StatusViewModel

  given reads: Reads[StatusViewModel] = Reads {
    case JsString("In progress")           => JsSuccess(InProgress)
    case JsString("Awaiting confirmation") => JsSuccess(AwaitingConfirmation)
    case JsString("Unsuccessful")          => JsSuccess(Unsuccessful)
    case JsString(other)                   => JsSuccess(Text(other))
    case _                                 => JsError("Invalid StatusViewModel")
  }

  given writes: Writes[StatusViewModel] = Writes {
    case InProgress           => JsString("In progress")
    case AwaitingConfirmation => JsString("Awaiting confirmation")
    case Unsuccessful         => JsString("Unsuccessful")
    case Text(other)          => JsString(other)
    case _: Link              => JsString("")
  }

  given format: Format[StatusViewModel] = Format(reads, writes)
}

sealed trait ReturnTypeViewModel

object ReturnTypeViewModel {
  case object Nil extends WithName("Nil") with ReturnTypeViewModel
  case object Standard extends WithName("Standard") with ReturnTypeViewModel
  case object Unknown extends WithName("Unknown") with ReturnTypeViewModel

  given reads: Reads[ReturnTypeViewModel] = Reads {
    case JsString("Nil")      => JsSuccess(Nil)
    case JsString("Standard") => JsSuccess(Standard)
    case JsString("Unknown")  => JsSuccess(Unknown)
    case _                    => JsError("Invalid ReturnTypeViewModel")
  }

  given writes: Writes[ReturnTypeViewModel] = Writes {
    case Nil      => JsString("Nil")
    case Standard => JsString("Standard")
    case Unknown  => JsString("Unknown")
  }

  given format: Format[ReturnTypeViewModel] =
    Format(reads, writes)
}
