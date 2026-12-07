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

package utils

import base.SpecBase

class UtilsSpec extends SpecBase {

  "Utils.sortByName" - {

    "should sort A-Z case-insensitively, with surname-first names ordered by surname and blank names last" in {
      val names = Seq("Smith, John", "", "acme Ltd", "Brown, Amy", "Zed Builders")

      Utils.sortByName(names)(identity) mustBe
        Seq("acme Ltd", "Brown, Amy", "Smith, John", "Zed Builders", "")
    }

    "should treat whitespace-only names as blank and sort them last" in {
      Utils.sortByName(Seq("  ", "Brown, Amy", "Adams, Zoe"))(identity) mustBe
        Seq("Adams, Zoe", "Brown, Amy", "  ")
    }

    "should ignore leading and trailing whitespace when comparing" in {
      Utils.sortByName(Seq("Brown, Amy", "  Adams, Zoe  "))(identity) mustBe
        Seq("  Adams, Zoe  ", "Brown, Amy")
    }

    "should keep the original order for names that are equal ignoring case (stable)" in {
      Utils.sortByName(Seq("smith, john" -> 1, "Smith, John" -> 2, "SMITH, JOHN" -> 3))(_._1).map(_._2) mustBe
        Seq(1, 2, 3)
    }

    "should return an empty sequence for empty input" in {
      Utils.sortByName(Seq.empty[String])(identity) mustBe Seq.empty
    }

    "should sort accented names alongside their base letter rather than after Z" in {
      Utils.sortByName(Seq("Zane Ltd", "Édith Co", "Adams"))(identity) mustBe
        Seq("Adams", "Édith Co", "Zane Ltd")
    }
  }
}
