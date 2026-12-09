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

package controllers.actions

import base.SpecBase
import connectors.ConstructionIndustrySchemeConnector
import models.CisTaxpayer
import models.requests.DataRequest
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import repositories.SessionRepository
import play.api.mvc.{AnyContent, Results}
import play.api.test.FakeRequest
import play.api.test.Helpers.OK
import services.{AuditService, ConstructionIndustrySchemeService}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class SchemeAuthorisationGuardSpec extends SpecBase with MockitoSugar {

  private given ExecutionContext = ExecutionContext.global

  private val taxpayer = CisTaxpayer(
    uniqueId = "1",
    taxOfficeNumber = "111",
    taxOfficeRef = "test111",
    aoDistrict = None,
    aoPayType = None,
    aoCheckCode = None,
    aoReference = None,
    validBusinessAddr = None,
    correlation = None,
    ggAgentId = None,
    employerName1 = None,
    employerName2 = None,
    agentOwnRef = None,
    schemeName = None,
    utr = None,
    enrolledSig = None
  )

  private def request(userAnswers: models.UserAnswers): DataRequest[AnyContent] =
    DataRequest(FakeRequest(), "user-id", userAnswers)

  private def run(guard: SchemeAuthorisationGuard, instanceId: String, ua: models.UserAnswers): Int =
    guard
      .forAuthorisedInstanceId(instanceId)
      .invokeBlock(request(ua), (_: DataRequest[AnyContent]) => Future.successful(Results.Ok))
      .futureValue
      .header
      .status

  private def runWithCachedInstanceId(
    guard: SchemeAuthorisationGuard,
    instanceId: String,
    ua: models.UserAnswers
  ): Int =
    guard
      .forInstanceId(instanceId)
      .invokeBlock(request(ua), (_: DataRequest[AnyContent]) => Future.successful(Results.Ok))
      .futureValue
      .header
      .status

  private def setup() = {
    val connector = mock[ConstructionIndustrySchemeConnector]
    val guard     = new SchemeAuthorisationGuard(
      mock[ConstructionIndustrySchemeService],
      connector,
      mock[SessionRepository],
      mock[AuditService]
    )
    (guard, connector)
  }

  "SchemeAuthorisationGuard.forInstanceId" - {
    "must allow a non-agent without calling the backend when the cached CisId matches" in {
      val (guard, connector) = setup()

      runWithCachedInstanceId(guard, "1", userAnswersWithCisId) mustBe OK

      verify(connector, never()).getCisTaxpayer()(any[HeaderCarrier])
    }
  }

  "SchemeAuthorisationGuard.forAuthorisedInstanceId" - {

    "must fall back to the backend when nothing is cached and allow a matching taxpayer" in {
      val (guard, connector) = setup()
      when(connector.getCisTaxpayer()(any[HeaderCarrier])).thenReturn(Future.successful(taxpayer))

      run(guard, "1", emptyUserAnswers) mustBe OK
      verify(connector).getCisTaxpayer()(any[HeaderCarrier])
    }

    "must reject a non-matching taxpayer" in {
      val (guard, connector) = setup()
      when(connector.getCisTaxpayer()(any[HeaderCarrier])).thenReturn(Future.successful(taxpayer))

      run(guard, "other", emptyUserAnswers) must not be OK
    }

    "must return a system error when the backend call fails and nothing is cached" in {
      val (guard, connector) = setup()
      when(connector.getCisTaxpayer()(any[HeaderCarrier])).thenReturn(Future.failed(new RuntimeException("boom")))

      run(guard, "1", emptyUserAnswers) must not be OK
    }
  }
}
