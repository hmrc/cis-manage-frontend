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

import config.FrontendAppConfig
import connectors.ConstructionIndustrySchemeConnector
import models.*
import models.agent.{AgentClientData, UpdateAgentClientRequest}
import models.history.*
import models.requests.*
import models.response.GetSubmittedMonthlyReturnsDataResponse
import models.verify.{SubcontractorVerificationData, VerificationRequestDetailData}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{mock, times, verify, verifyNoMoreInteractions, when}
import org.mockito.Mockito.verifyNoInteractions
import org.scalatest.TryValues.convertTryToSuccessOrFailure
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import pages.*
import repositories.SessionRepository
import play.api.i18n.Lang
import uk.gov.hmrc.http.HeaderCarrier
import viewmodels.{ActionLinkViewModel, IncompleteReturnsRowViewModel, ReturnTypeViewModel, StatusViewModel}
import viewmodels.agent.AgentLandingViewModel

import java.time.LocalDateTime
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Failure

class ManageServiceSpec extends AnyWordSpec with ScalaFutures with Matchers {

  implicit val hc: HeaderCarrier            = HeaderCarrier()
  implicit val lang: Lang                   = Lang("en")
  implicit val ec: ExecutionContext         = global
  implicit val appConfig: FrontendAppConfig = mock(classOf[FrontendAppConfig])

  private def newService(): (
    ManageService,
    ConstructionIndustrySchemeConnector,
    SessionRepository
  ) = {
    val connector   = mock(classOf[ConstructionIndustrySchemeConnector])
    val sessionRepo = mock(classOf[SessionRepository])
    val service     = new ManageService(connector, sessionRepo)
    (service, connector, sessionRepo)
  }

  private def createTaxpayer(
    id: String = "CIS-123",
    ton: String = "111",
    tor: String = "test111",
    name1: Option[String] = Some("TEST LTD"),
    schemeName: Option[String] = Some("ABC Construction LTD"),
    utr: Option[String] = Some("1234567890")
  ): CisTaxpayer =
    CisTaxpayer(
      uniqueId = id,
      taxOfficeNumber = ton,
      taxOfficeRef = tor,
      aoDistrict = None,
      aoPayType = None,
      aoCheckCode = None,
      aoReference = None,
      validBusinessAddr = None,
      correlation = None,
      ggAgentId = None,
      employerName1 = name1,
      employerName2 = None,
      agentOwnRef = None,
      schemeName = schemeName,
      utr = utr,
      enrolledSig = None
    )

  "resolveAndStoreCisId" should {

    "return existing cisId from UserAnswers without calling BE" in {
      val (service, connector, sessionRepo) = newService()

      val existing    = "CIS-001"
      val emptyUa     = UserAnswers("test-user")
      val uaWithCisId = emptyUa.set(CisIdPage, existing).get

      val (cisId, savedUa) = service.resolveAndStoreCisId(uaWithCisId).futureValue
      cisId mustBe existing
      savedUa mustBe uaWithCisId

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "fetch taxpayer when missing, store cisId in session, and return updated UA" in {
      val (service, connector, sessionRepo) = newService()

      val emptyUa  = UserAnswers("test-user")
      val taxpayer = createTaxpayer()

      when(connector.getCisTaxpayer()(any[HeaderCarrier]))
        .thenReturn(Future.successful(taxpayer))
      when(sessionRepo.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val (cisId, savedUa) = service.resolveAndStoreCisId(emptyUa).futureValue

      cisId mustBe "CIS-123"
      savedUa.get(CisIdPage) mustBe Some("CIS-123")
      savedUa.get(ContractorNamePage) mustBe Some("ABC Construction LTD")
      savedUa.get(EmployerReferencePage) mustBe Some("111/test111")
      savedUa.get(UniqueTaxReferencePage) mustBe Some("1234567890")

      val uaCaptor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
      verify(sessionRepo).set(uaCaptor.capture())

      val persistedUa = uaCaptor.getValue
      persistedUa.get(CisIdPage) mustBe Some("CIS-123")
      persistedUa.get(ContractorNamePage) mustBe Some("ABC Construction LTD")
      persistedUa.get(EmployerReferencePage) mustBe Some("111/test111")
      persistedUa.get(UniqueTaxReferencePage) mustBe Some("1234567890")

      verify(connector).getCisTaxpayer()(any[HeaderCarrier])
      verifyNoMoreInteractions(connector)
    }

    "fail when BE returns empty uniqueId" in {
      val (service, connector, sessionRepo) = newService()
      val emptyUa                           = UserAnswers("test-user")

      val emptyTaxpayer = createTaxpayer(id = " ", name1 = None)

      when(connector.getCisTaxpayer()(any[HeaderCarrier]))
        .thenReturn(Future.successful(emptyTaxpayer))

      val ex = intercept[RuntimeException] {
        service.resolveAndStoreCisId(emptyUa).futureValue
      }
      ex.getMessage must include("Empty cisId (uniqueId) returned from /cis/taxpayer")

      verify(connector).getCisTaxpayer()(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "fail when adding cisId to UserAnswers returns an error" in {
      val (service, connector, sessionRepo) = newService()

      val taxpayer = createTaxpayer()
      when(connector.getCisTaxpayer()(any[HeaderCarrier]))
        .thenReturn(Future.successful(taxpayer))

      val ua = mock(classOf[UserAnswers])
      when(ua.get(CisIdPage)).thenReturn(None)
      when(ua.set(CisIdPage, "CIS-123"))
        .thenReturn(Failure(new RuntimeException("UA set failed")))

      val ex = intercept[RuntimeException] {
        service.resolveAndStoreCisId(ua).futureValue
      }
      ex.getMessage must include("UA set failed")

      verifyNoInteractions(sessionRepo)
      verify(connector).getCisTaxpayer()(any[HeaderCarrier])
      verifyNoMoreInteractions(connector)
    }
  }

  private def createClient(
    id: String = "CLIENT-123",
    ton: String = "111",
    tor: String = "test111",
    utr: Option[String] = Some("1234567890")
  ): CisTaxpayerSearchResult =
    CisTaxpayerSearchResult(
      uniqueId = id,
      taxOfficeNumber = ton,
      taxOfficeRef = tor,
      agentOwnRef = Some("abc123"),
      schemeName = None,
      utr = utr
    )

  "resolveAndStoreAgentClients" should {

    "return existing clients from UserAnswers without calling BE" in {
      val (service, connector, sessionRepo) = newService()

      val existingClients = List(createClient("CLIENT-001"), createClient("CLIENT-002"))
      val emptyUa         = UserAnswers("test-user")
      val uaWithClients   = emptyUa.set(AgentClientsPage, existingClients).get

      val (clients, savedUa) = service.resolveAndStoreAgentClients(uaWithClients)(using hc).futureValue
      clients mustBe existingClients
      savedUa mustBe uaWithClients

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "fetch clients when missing, store in session, and return updated UA" in {
      val (service, connector, sessionRepo) = newService()

      val emptyUa       = UserAnswers("test-user")
      val clientsFromBe = List(createClient("CLIENT-001"), createClient("CLIENT-002"))

      when(connector.getAllClients(any[HeaderCarrier]))
        .thenReturn(Future.successful(clientsFromBe))
      when(sessionRepo.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val (clients, savedUa) = service.resolveAndStoreAgentClients(emptyUa)(using hc).futureValue

      clients mustBe clientsFromBe
      savedUa.get(AgentClientsPage) mustBe Some(clientsFromBe)

      val uaCaptor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
      verify(sessionRepo).set(uaCaptor.capture())
      uaCaptor.getValue.get(AgentClientsPage) mustBe Some(clientsFromBe)

      verify(connector).getAllClients(any[HeaderCarrier])
      verifyNoMoreInteractions(connector)
    }

    "return empty list when BE returns no clients" in {
      val (service, connector, sessionRepo) = newService()

      val emptyUa      = UserAnswers("test-user")
      val emptyClients = List.empty[CisTaxpayerSearchResult]

      when(connector.getAllClients(any[HeaderCarrier]))
        .thenReturn(Future.successful(emptyClients))
      when(sessionRepo.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val (clients, savedUa) = service.resolveAndStoreAgentClients(emptyUa)(using hc).futureValue

      clients mustBe empty
      savedUa.get(AgentClientsPage) mustBe Some(emptyClients)

      verify(connector).getAllClients(any[HeaderCarrier])
      verify(sessionRepo).set(any[UserAnswers])
    }

    "fail when BE call fails" in {
      val (service, connector, sessionRepo) = newService()

      val emptyUa = UserAnswers("test-user")

      when(connector.getAllClients(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Backend error")))

      val ex = intercept[RuntimeException] {
        service.resolveAndStoreAgentClients(emptyUa)(using hc).futureValue
      }
      ex.getMessage must include("Backend error")

      verify(connector).getAllClients(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "fail when session repository fails to save" in {
      val (service, connector, sessionRepo) = newService()

      val emptyUa       = UserAnswers("test-user")
      val clientsFromBe = List(createClient())

      when(connector.getAllClients(any[HeaderCarrier]))
        .thenReturn(Future.successful(clientsFromBe))
      when(sessionRepo.set(any[UserAnswers]))
        .thenReturn(Future.failed(new RuntimeException("Session save failed")))

      val ex = intercept[RuntimeException] {
        service.resolveAndStoreAgentClients(emptyUa)(using hc).futureValue
      }
      ex.getMessage must include("Session save failed")

      verify(connector).getAllClients(any[HeaderCarrier])
      verify(sessionRepo).set(any[UserAnswers])
    }
  }

  "getAgentLandingData" should {

    val userId = "some-user-id"

    "fail when AgentClientsPage is missing from UserAnswers" in {
      val (service, connector, sessionRepo) = newService()
      val ua                                = UserAnswers("test-user")

      val ex = intercept[RuntimeException] {
        service.getAgentLandingData("CLIENT-001", ua, userId).futureValue
      }

      ex.getMessage must include("AgentClientsPage missing in UserAnswers")
      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "fail when the client with given uniqueId is not present in AgentClientsPage" in {
      val (service, connector, sessionRepo) = newService()

      val clients      = List(createClient("CLIENT-001"), createClient("CLIENT-002"))
      val uaWithClient = UserAnswers("test-user").set(AgentClientsPage, clients).get

      val ex = intercept[RuntimeException] {
        service.getAgentLandingData("OTHER-ID", uaWithClient, userId).futureValue
      }

      ex.getMessage must include("Client with uniqueId=OTHER-ID not found in AgentClientsPage")
      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "fetch taxpayer, update client UTR in session, and return AgentLandingViewModel" in {
      val (service, connector, sessionRepo) = newService()
      val uniqueId                          = "CLIENT-123"
      val baseClient                        = createClient(id = uniqueId, utr = None)
        .copy(schemeName = Some("ABC Construction Ltd"))
      val otherClient                       = createClient(id = "CLIENT-999")

      val clients  = List(baseClient, otherClient)
      val ua       = UserAnswers("test-user").set(AgentClientsPage, clients).get
      val taxpayer =
        createTaxpayer(id = uniqueId, name1 = Some("ABC Construction Ltd"))
          .copy(utr = Some("5555555555"))

      when(connector.getAgentClientTaxpayer(any[String], any[String])(any[HeaderCarrier]))
        .thenReturn(Future.successful(taxpayer))

      when(sessionRepo.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      when(connector.saveAgentClient(any[String], any[AgentClientData])(using any()))
        .thenReturn(Future.unit)

      val result: AgentLandingViewModel =
        service.getAgentLandingData(uniqueId, ua, userId).futureValue

      result.schemeName mustBe "ABC Construction Ltd"
      result.employerRef mustBe "111/test111"

      val uaCaptor: ArgumentCaptor[UserAnswers] =
        ArgumentCaptor.forClass(classOf[UserAnswers])

      verify(sessionRepo).set(uaCaptor.capture())

      val storedClientsOpt =
        uaCaptor.getValue.get(AgentClientsPage)

      storedClientsOpt.isDefined mustBe true
      val storedClients = storedClientsOpt.get

      val updatedClientOpt = storedClients.find(_.uniqueId == uniqueId)
      updatedClientOpt.flatMap(_.utr) mustBe Some("5555555555")

      val agentClientData = AgentClientData("CLIENT-123", "111", "test111", Some("ABC Construction Ltd"))
      verify(connector).getAgentClientTaxpayer("111", "test111")(hc)
      verify(connector).saveAgentClient("some-user-id", agentClientData)(hc)
      verifyNoMoreInteractions(connector)
    }
  }

  "getClientByEmployerReference" should {

    "must return tax payer search result by empRef key" in {

      val okResponse = CisTaxpayer(
        uniqueId = "CIS-123",
        taxOfficeNumber = "111",
        taxOfficeRef = "test111",
        aoDistrict = None,
        aoPayType = None,
        aoCheckCode = None,
        aoReference = None,
        validBusinessAddr = None,
        correlation = None,
        ggAgentId = None,
        employerName1 = Some("TEST LTD"),
        employerName2 = None,
        agentOwnRef = None,
        schemeName = Option("ABCD"),
        utr = Some("1234567890"),
        enrolledSig = None
      )

      val (service, connector, sessionRepo) = newService()

      when(connector.getAgentClientTaxpayer(any[String], any[String])(any[HeaderCarrier]))
        .thenReturn(Future.successful(okResponse))

      service.getClientByEmployerReference(any[String], any[String])(any[HeaderCarrier]).futureValue mustBe okResponse

      verify(connector).getAgentClientTaxpayer(any[String], any[String])(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "getUnsubmittedMonthlyReturns" should {

    "delegate to connector and return raw response" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"

      val resp = UnsubmittedMonthlyReturnsResponse(
        unsubmittedCisReturns = Seq(
          UnsubmittedMonthlyReturnsRow(
            taxYear = 2025,
            taxMonth = 1,
            returnType = ReturnTypeViewModel.Nil,
            status = StatusViewModel.InProgress,
            monthlyReturnId = 123L,
            lastUpdate = Some(LocalDateTime.parse("2025-01-01T00:00:00")),
            amendment = Some("N"),
            deletable = true
          )
        )
      )

      when(connector.getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      service.getUnsubmittedMonthlyReturns(instanceId).futureValue mustBe resp

      verify(connector).getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "getUnsubmittedMonthlyReturnRows" should {

    "delegate to connector and return mapped row view models" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"

      when(appConfig.submissionInProgressUrl(any[String]))
        .thenReturn("/submission-in-progress")
      when(appConfig.submissionUnsuccessfulCannotResubmitUrl(any[String]))
        .thenReturn("/submission-unsuccessful")

      val resp = UnsubmittedMonthlyReturnsResponse(
        unsubmittedCisReturns = Seq(
          UnsubmittedMonthlyReturnsRow(
            taxYear = 2025,
            taxMonth = 1,
            returnType = ReturnTypeViewModel.Nil,
            status = StatusViewModel.InProgress,
            monthlyReturnId = 123L,
            lastUpdate = Some(LocalDateTime.parse("2025-01-01T00:00:00")),
            amendment = Some("N"),
            deletable = true
          )
        )
      )

      when(connector.getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      when(connector.getSubmittedMonthlyReturns(any[String])(any[HeaderCarrier]))
        .thenReturn(
          Future.successful(
            SubmittedReturnsData(
              scheme = SubmittedSchemeData(name = "Test", taxOfficeNumber = "123", taxOfficeReference = "AB456"),
              monthlyReturns = Seq.empty,
              submissions = Seq.empty
            )
          )
        )

      service.getUnsubmittedMonthlyReturnRows(instanceId).futureValue mustBe Seq(
        IncompleteReturnsRowViewModel(
          returnPeriodEnd = "Jan 2025",
          returnType = ReturnTypeViewModel.Nil,
          lastUpdate = "1 Jan 2025",
          status = StatusViewModel.InProgress,
          action = Seq(
            ActionLinkViewModel(
              textKey = "incompleteReturns.action.continue",
              href = controllers.history.routes.IncompleteReturnsController.onContinueRedirect(instanceId, 123L).url,
              hiddenTextKey = Some("incompleteReturns.action.continue.hidden")
            ),
            ActionLinkViewModel(
              textKey = "incompleteReturns.action.delete",
              href = controllers.history.routes.IncompleteReturnsController.onDeleteRedirect(instanceId, 123L).url,
              hiddenTextKey = Some("incompleteReturns.action.delete.hidden")
            )
          ),
          amendment = Some("N")
        )
      )

      verify(connector, times(1)).getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val boom                              = new RuntimeException("Backend error")

      when(connector.getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.getUnsubmittedMonthlyReturns(instanceId).failed.futureValue
      ex mustBe boom

      verify(connector).getUnsubmittedMonthlyReturns(any[String])(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    // Multi-tab
    "use the multi-tab amendment URL when enabled and the legacy URL when disabled" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "CIS-123"

      val record = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = 123L,
        taxYear = 2025,
        taxMonth = 1,
        returnType = ReturnTypeViewModel.Standard,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = true
      )

      when(connector.getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(
          Future.successful(UnsubmittedMonthlyReturnsResponse(unsubmittedCisReturns = Seq(record)))
        )

      when(connector.getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(
          Future.successful(
            SubmittedReturnsData(
              scheme = SubmittedSchemeData(name = "Test", taxOfficeNumber = "123", taxOfficeReference = "AB456"),
              monthlyReturns = Seq.empty,
              submissions = Seq.empty
            )
          )
        )

      when(appConfig.continueAmendReturnJourneyMultiTabUrl(instanceId, "2025", "1", false))
        .thenReturn("/amend/multi-tab")

      when(appConfig.continueAmendReturnJourneyUrl(instanceId, "2025", "1", false))
        .thenReturn("/amend")

      when(appConfig.multiTabEnabled).thenReturn(true)

      val multiTabRows = service.getUnsubmittedMonthlyReturnRows(instanceId).futureValue

      multiTabRows.head.action.head.href mustBe "/amend/multi-tab"

      when(appConfig.multiTabEnabled).thenReturn(false)

      val legacyRows = service.getUnsubmittedMonthlyReturnRows(instanceId).futureValue

      legacyRows.head.action.head.href mustBe "/amend"

      verifyNoInteractions(sessionRepo)
    }
  }

  "getSubmittedMonthlyReturns" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"

      val resp = SubmittedReturnsData(
        scheme = SubmittedSchemeData(
          name = "ABC Construction Ltd",
          taxOfficeNumber = "123",
          taxOfficeReference = "AB456"
        ),
        monthlyReturns = Seq(
          SubmittedMonthlyReturnData(
            monthlyReturnId = 1L,
            taxYear = 2025,
            taxMonth = 1,
            nilReturnIndicator = "Y",
            status = "SUBMITTED",
            amendment = "N",
            supersededBy = None,
            amendmentStatus = None,
            monthlyReturnItems = None
          )
        ),
        submissions = Seq(
          SubmittedSubmissionData(
            submissionId = 100L,
            submissionType = Some("MONTHLY_RETURN"),
            activeObjectId = Some(1L),
            status = "ACCEPTED",
            hmrcMarkGenerated = None,
            hmrcMarkGgis = None,
            emailRecipient = Some("test@test.com"),
            acceptedTime = None
          )
        )
      )

      when(connector.getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      service.getSubmittedMonthlyReturns(instanceId).futureValue mustBe resp

      verify(connector).getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val boom                              = new RuntimeException("Backend error")

      when(connector.getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.getSubmittedMonthlyReturns(instanceId).failed.futureValue
      ex mustBe boom

      verify(connector).getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "buildReturnsLandingContext" should {

    "return Some(context) for agent when name + client exist and connector returns returns" in {
      val (service, connector, sessionRepo) = newService()

      when(appConfig.fileStandardReturnUrl(any[String])).thenReturn("/standard")
      when(appConfig.fileNilReturnUrl(any[String])).thenReturn("/nil")

      val instanceId = "CLIENT-123"
      val client     = createClient(id = instanceId).copy(schemeName = Some("Client Ltd"))

      val ua = UserAnswers("test-user").set(AgentClientsPage, List(client)).get

      val mockResponse = UnsubmittedMonthlyReturnsResponse(
        unsubmittedCisReturns = Seq(
          UnsubmittedMonthlyReturnsRow(
            2025,
            1,
            ReturnTypeViewModel.Nil,
            StatusViewModel.InProgress,
            3000L,
            None,
            Some("Y"),
            true
          ),
          UnsubmittedMonthlyReturnsRow(
            2025,
            2,
            ReturnTypeViewModel.Nil,
            StatusViewModel.InProgress,
            3001L,
            Some(LocalDateTime.now()),
            Some("Y"),
            true
          )
        )
      )

      when(connector.getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.successful(mockResponse))

      val context = service.buildReturnsLandingContext(instanceId, ua, isAgent = true).futureValue

      context.isDefined mustBe true
      context.get.contractorName mustBe "Client Ltd"
      context.get.standardReturnLink mustBe "/standard"
      context.get.nilReturnLink mustBe "/nil"

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "return None for agent when client missing" in {
      val (service, connector, sessionRepo) = newService()

      val ua = UserAnswers("test-user").set(AgentClientsPage, List(createClient("OTHER"))).get

      val context = service.buildReturnsLandingContext("CLIENT-123", ua, isAgent = true).futureValue
      context mustBe None

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "return Some(context) for org when ContractorNamePage exists" in {
      val (service, connector, sessionRepo) = newService()

      when(appConfig.fileStandardReturnUrl).thenReturn("/standard-org")
      when(appConfig.fileNilReturnUrl).thenReturn("/nil-org")

      val ua = UserAnswers("test-user").set(ContractorNamePage, "Org Ltd").get

      val context = service.buildReturnsLandingContext("CIS-123", ua, isAgent = false).futureValue

      context.isDefined mustBe true
      context.get.contractorName mustBe "Org Ltd"
      context.get.standardReturnLink mustBe "/standard-org"
      context.get.nilReturnLink mustBe "/nil-org"

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "return None for org when ContractorNamePage missing" in {
      val (service, connector, sessionRepo) = newService()

      val ua = UserAnswers("test-user")

      val context = service.buildReturnsLandingContext("CIS-123", ua, isAgent = false).futureValue
      context mustBe None

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }
  }

  "checkUnsubmittedMonthlyReturnDeletion" should {

    "delegate to connector and return Deletable record" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val monthlyReturnId                   = 3000L

      val userAnswersWithCisId: UserAnswers = UserAnswers("userId").set(CisIdPage, instanceId).success.value

      val mockDataRow = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = monthlyReturnId,
        taxYear = 2025,
        taxMonth = 1,
        returnType = ReturnTypeViewModel.Nil,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = true
      )

      val resp = UnsubmittedMonthlyReturnsResponse(unsubmittedCisReturns = Seq(mockDataRow))

      when(connector.getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      val out = service.checkUnsubmittedMonthlyReturnDeletion(userAnswersWithCisId, monthlyReturnId).futureValue
      out mustBe Deletable(mockDataRow)

      verify(connector).getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "delegate to connector and return NotDeletable record" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val monthlyReturnId                   = 3000L

      val userAnswersWithCisId: UserAnswers = UserAnswers("userId").set(CisIdPage, instanceId).success.value

      val mockDataRow = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = monthlyReturnId,
        taxYear = 2025,
        taxMonth = 1,
        returnType = ReturnTypeViewModel.Nil,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = false
      )

      val resp = UnsubmittedMonthlyReturnsResponse(unsubmittedCisReturns = Seq(mockDataRow))

      when(connector.getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      val out = service.checkUnsubmittedMonthlyReturnDeletion(userAnswersWithCisId, monthlyReturnId).futureValue
      out mustBe NotDeletable

      verify(connector).getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "return error when CisId is missing in the user answers" in {
      val (service, connector, sessionRepo) = newService()
      val monthlyReturnId                   = 3000L

      val userAnswers: UserAnswers = UserAnswers("userId")

      val exception = service.checkUnsubmittedMonthlyReturnDeletion(userAnswers, monthlyReturnId).failed.futureValue
      exception mustBe a[RuntimeException]
      exception.getMessage mustBe "Missing instanceId in user answers"

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val monthlyReturnId                   = 3000L

      val userAnswersWithCisId: UserAnswers = UserAnswers("userId").set(CisIdPage, instanceId).success.value

      val boom = new RuntimeException("Backend error")

      when(connector.getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.checkUnsubmittedMonthlyReturnDeletion(userAnswersWithCisId, monthlyReturnId).failed.futureValue
      ex mustBe boom

      verify(connector).getUnsubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "deleteUnsubmittedMonthlyReturn" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"

      val userAnswersWithCisId: UserAnswers = UserAnswers("userId").set(CisIdPage, instanceId).success.value

      val dataRow = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = 3000L,
        taxYear = 2026,
        taxMonth = 4,
        returnType = ReturnTypeViewModel.Nil,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = true
      )

      val expectedRequest = DeleteUnsubmittedMonthlyReturnRequest(
        instanceId = instanceId,
        taxYear = 2026,
        taxMonth = 4,
        amendment = "Y"
      )

      when(connector.deleteUnsubmittedMonthlyReturn(eqTo(expectedRequest))(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      service.deleteUnsubmittedMonthlyReturn(userAnswersWithCisId, dataRow).futureValue mustBe ()

      verify(connector).deleteUnsubmittedMonthlyReturn(eqTo(expectedRequest))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "return error when CisId is missing in the user answers" in {
      val (service, connector, sessionRepo) = newService()

      val userAnswers: UserAnswers = UserAnswers("userId")

      val dataRow = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = 3000L,
        taxYear = 2026,
        taxMonth = 4,
        returnType = ReturnTypeViewModel.Nil,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = true
      )

      val exception = service.deleteUnsubmittedMonthlyReturn(userAnswers, dataRow).failed.futureValue
      exception mustBe a[RuntimeException]
      exception.getMessage mustBe "Missing instanceId in user answers"

      verifyNoInteractions(connector)
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"

      val userAnswersWithCisId: UserAnswers = UserAnswers("userId").set(CisIdPage, instanceId).success.value

      val boom = new RuntimeException("Backend error")

      val dataRow = UnsubmittedMonthlyReturnsRow(
        monthlyReturnId = 3000L,
        taxYear = 2026,
        taxMonth = 4,
        returnType = ReturnTypeViewModel.Nil,
        status = StatusViewModel.InProgress,
        lastUpdate = None,
        amendment = Some("Y"),
        deletable = true
      )

      val expectedRequest = DeleteUnsubmittedMonthlyReturnRequest(
        instanceId = instanceId,
        taxYear = 2026,
        taxMonth = 4,
        amendment = "Y"
      )

      when(connector.deleteUnsubmittedMonthlyReturn(eqTo(expectedRequest))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.deleteUnsubmittedMonthlyReturn(userAnswersWithCisId, dataRow).failed.futureValue
      ex mustBe boom

      verify(connector).deleteUnsubmittedMonthlyReturn(eqTo(expectedRequest))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "getSubmittedTaxYears" should {

    "return sorted distinct tax years from submitted monthly returns" in {
      val (service, connector, _) = newService()
      val instanceId              = "CIS-123"

      val resp = SubmittedReturnsData(
        scheme = SubmittedSchemeData(
          name = "ABC Construction Ltd",
          taxOfficeNumber = "123",
          taxOfficeReference = "AB456"
        ),
        monthlyReturns = Seq(
          // April 2024 -> 2024-04-05 -> 2023 to 2024
          SubmittedMonthlyReturnData(
            monthlyReturnId = 1L,
            taxYear = 2024,
            taxMonth = 4,
            nilReturnIndicator = "Y",
            status = "SUBMITTED",
            amendment = "N",
            supersededBy = None,
            amendmentStatus = None,
            monthlyReturnItems = None
          ),
          // May 2024 -> 2024-05-05 -> 2024 to 2025
          SubmittedMonthlyReturnData(
            monthlyReturnId = 2L,
            taxYear = 2024,
            taxMonth = 5,
            nilReturnIndicator = "Y",
            status = "SUBMITTED",
            amendment = "N",
            supersededBy = None,
            amendmentStatus = None,
            monthlyReturnItems = None
          ),
          // March 2023 -> 2023-03-05 -> 2022 to 2023
          SubmittedMonthlyReturnData(
            monthlyReturnId = 3L,
            taxYear = 2023,
            taxMonth = 3,
            nilReturnIndicator = "Y",
            status = "SUBMITTED",
            amendment = "N",
            supersededBy = None,
            amendmentStatus = None,
            monthlyReturnItems = None
          ),
          // April 2023 -> 2023-04-05 -> 2022 to 2023
          SubmittedMonthlyReturnData(
            monthlyReturnId = 4L,
            taxYear = 2023,
            taxMonth = 4,
            nilReturnIndicator = "Y",
            status = "SUBMITTED",
            amendment = "N",
            supersededBy = None,
            amendmentStatus = None,
            monthlyReturnItems = None
          )
        ),
        submissions = Seq(
          SubmittedSubmissionData(
            submissionId = 100L,
            submissionType = Some("MONTHLY_RETURN"),
            activeObjectId = Some(1L),
            status = "ACCEPTED",
            hmrcMarkGenerated = None,
            hmrcMarkGgis = None,
            emailRecipient = Some("test@test.com"),
            acceptedTime = None
          )
        )
      )

      when(connector.getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.successful(resp))

      val result = service.getSubmittedTaxYears(instanceId).futureValue

      result mustBe Seq((2022, 2023), (2023, 2024), (2024, 2025))
    }

    "propagate failure from connector" in {
      val (service, connector, _) = newService()
      val instanceId              = "CIS-123"
      val boom                    = new RuntimeException("Backend error")

      when(connector.getSubmittedMonthlyReturns(eqTo(instanceId))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.getSubmittedTaxYears(instanceId).failed.futureValue
      ex mustBe boom
    }
  }

  "getSubmittedMonthlyReturnsData" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val taxYear                           = 2026
      val taxMonth                          = 4
      val amendment                         = "N"

      val expectedRequest = GetSubmittedMonthlyReturnsDataRequest(
        instanceId = instanceId,
        taxYear = taxYear,
        taxMonth = taxMonth,
        amendment = amendment
      )

      val mockResponse = GetSubmittedMonthlyReturnsDataResponse(
        scheme = SubmittedSchemeData("Scheme Name", "163", "AB0063"),
        monthlyReturnId = 3000L,
        taxYear = 2025,
        taxMonth = 1,
        nilReturnIndicator = "N",
        monthlyReturnItems = Seq.empty,
        submission = Some(
          SubmittedSubmissionData(
            submissionId = 10L,
            submissionType = Some("Original"),
            activeObjectId = Some(20L),
            status = "Accepted",
            hmrcMarkGenerated = Some("mark1"),
            hmrcMarkGgis = Some("ggis1"),
            emailRecipient = Some("test@example.com"),
            acceptedTime = Some(LocalDateTime.parse("2025-01-01T12:00:00"))
          )
        )
      )
      when(connector.getSubmittedMonthlyReturnsData(eqTo(expectedRequest))(any[HeaderCarrier]))
        .thenReturn(Future.successful(mockResponse))

      val out = service.getSubmittedMonthlyReturnsData(instanceId, taxYear, taxMonth, amendment).futureValue
      out mustBe mockResponse

      verify(connector).getSubmittedMonthlyReturnsData(eqTo(expectedRequest))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val instanceId                        = "900063"
      val taxYear                           = 2026
      val taxMonth                          = 4
      val amendment                         = "Y"
      val boom                              = new RuntimeException("Backend error")

      val expectedRequest = GetSubmittedMonthlyReturnsDataRequest(
        instanceId = instanceId,
        taxYear = taxYear,
        taxMonth = taxMonth,
        amendment = amendment
      )

      when(connector.getSubmittedMonthlyReturnsData(eqTo(expectedRequest))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.getSubmittedMonthlyReturnsData(instanceId, taxYear, taxMonth, amendment).failed.futureValue
      ex mustBe boom

      verify(connector).getSubmittedMonthlyReturnsData(eqTo(expectedRequest))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "getVerificationRequestDetail" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()

      val instanceId         = "900063"
      val verificationNumber = "V001"

      val mockResponse = VerificationRequestDetailData(
        verificationNumber = verificationNumber,
        dateTimeSubmitted = LocalDateTime.parse("2026-04-06T10:15:30"),
        subcontractorsToVerify = Seq(
          SubcontractorVerificationData(
            name = "Subcontractor A",
            verificationNumber = "0987654321"
          )
        ),
        subcontractorsToReverify = Seq(
          SubcontractorVerificationData(
            name = "Subcontractor B",
            verificationNumber = "0987654322"
          )
        )
      )

      when(
        connector.getVerificationRequestDetail(eqTo(instanceId), eqTo(verificationNumber))(any[HeaderCarrier])
      ).thenReturn(Future.successful(mockResponse))

      val result =
        service.getVerificationRequestDetail(instanceId, verificationNumber).futureValue

      result mustBe mockResponse

      verify(connector)
        .getVerificationRequestDetail(eqTo(instanceId), eqTo(verificationNumber))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()

      val instanceId         = "900063"
      val verificationNumber = "V001"
      val boom               = new RuntimeException("Backend error")

      when(
        connector.getVerificationRequestDetail(eqTo(instanceId), eqTo(verificationNumber))(any[HeaderCarrier])
      ).thenReturn(Future.failed(boom))

      val ex =
        service.getVerificationRequestDetail(instanceId, verificationNumber).failed.futureValue

      ex mustBe boom

      verify(connector)
        .getVerificationRequestDetail(eqTo(instanceId), eqTo(verificationNumber))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "updateClient" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()
      val clientRef                         = "123456"
      val request                           = UpdateAgentClientRequest(taxOfficeNumber = "123", taxOfficeReference = "ABC123", clientRef)

      val uniqueId = "900063"

      val existingClients = List(createClient(uniqueId, "123", "ABC123"), createClient("CLIENT-002", "456", "XYZ456"))

      val userAnswers: UserAnswers = UserAnswers("userId")
        .set(AgentClientsPage, existingClients)
        .success
        .value

      when(connector.updateClient(eqTo(request))(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      service.updateClient(uniqueId, userAnswers, clientRef).futureValue mustBe ()

      verify(connector).updateClient(eqTo(request))(any[HeaderCarrier])
    }

    "return error when AgentClientsPage is missing in the user answers" in {
      val (service, connector, sessionRepo) = newService()

      val uniqueId = "900063"

      val userAnswers: UserAnswers = UserAnswers("userId")
      val clientRef                = "123456"
      val exception                = service.updateClient(uniqueId, userAnswers, clientRef).failed.futureValue
      exception mustBe a[RuntimeException]
      exception.getMessage mustBe "AgentClientsPage not found in user answers"

      verifyNoInteractions(connector)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()
      val clientRef                         = "123456"
      val request                           = UpdateAgentClientRequest(taxOfficeNumber = "123", taxOfficeReference = "ABC123", clientRef)

      val uniqueId        = "900063"
      val existingClients = List(createClient(uniqueId, "123", "ABC123"), createClient("CLIENT-002", "456", "XYZ456"))

      val userAnswers: UserAnswers = UserAnswers("userId")
        .set(AgentClientsPage, existingClients)
        .success
        .value

      val boom = new RuntimeException("Backend error")

      when(connector.updateClient(eqTo(request))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.updateClient(uniqueId, userAnswers, clientRef).failed.futureValue
      ex mustBe boom

      verify(connector).updateClient(eqTo(request))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }

  "removeClient" should {

    "delegate to connector and return response (happy path)" in {
      val (service, connector, sessionRepo) = newService()

      val request = RemoveAgentClientRequest(taxOfficeNumber = "123", taxOfficeReference = "ABC123")

      val uniqueId        = "900063"
      val existingClients = List(createClient(uniqueId, "123", "ABC123"), createClient("CLIENT-002", "456", "XYZ456"))

      val userAnswers: UserAnswers = UserAnswers("userId")
        .set(AgentClientsPage, existingClients)
        .success
        .value

      when(connector.removeClient(eqTo(request))(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      service.removeClient(uniqueId, userAnswers).futureValue mustBe ()

      verify(connector).removeClient(eqTo(request))(any[HeaderCarrier])
    }

    "return error when AgentClientsPage is missing in the user answers" in {
      val (service, connector, sessionRepo) = newService()

      val uniqueId = "900063"

      val userAnswers: UserAnswers = UserAnswers("userId")

      val exception = service.removeClient(uniqueId, userAnswers).failed.futureValue
      exception mustBe a[RuntimeException]
      exception.getMessage mustBe "Missing AgentClientsPage in user answers"

      verifyNoInteractions(connector)
    }

    "propagate failure from connector" in {
      val (service, connector, sessionRepo) = newService()

      val request = RemoveAgentClientRequest(taxOfficeNumber = "123", taxOfficeReference = "ABC123")

      val uniqueId        = "900063"
      val existingClients = List(createClient(uniqueId, "123", "ABC123"), createClient("CLIENT-002", "456", "XYZ456"))

      val userAnswers: UserAnswers = UserAnswers("userId")
        .set(AgentClientsPage, existingClients)
        .success
        .value

      val boom = new RuntimeException("Backend error")

      when(connector.removeClient(eqTo(request))(any[HeaderCarrier]))
        .thenReturn(Future.failed(boom))

      val ex = service.removeClient(uniqueId, userAnswers).failed.futureValue
      ex mustBe boom

      verify(connector).removeClient(eqTo(request))(any[HeaderCarrier])
      verifyNoInteractions(sessionRepo)
    }
  }
}
