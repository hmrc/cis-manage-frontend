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
import models.history.SubmittedReturnsData
import models.verify.VerificationRequestDetailData
import models.requests.*
import models.response.*
import pages.*
import play.api.Logging
import play.api.i18n.Lang
import repositories.SessionRepository
import uk.gov.hmrc.http.HeaderCarrier
import utils.DateTimeFormats
import viewmodels.*
import viewmodels.agent.AgentLandingViewModel

import java.time.*
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class ManageService @Inject() (
  cisConnector: ConstructionIndustrySchemeConnector,
  sessionRepository: SessionRepository
)(implicit appConfig: FrontendAppConfig, ec: ExecutionContext)
    extends Logging {

  def resolveAndStoreCisId(ua: UserAnswers)(implicit hc: HeaderCarrier): Future[(String, UserAnswers)] =
    ua.get(CisIdPage) match {
      case Some(cisId) => Future.successful((cisId, ua))
      case None        =>
        logger.info("[resolveAndStoreCisId] cache-miss: fetching CIS taxpayer from backend")
        cisConnector.getCisTaxpayer().flatMap { taxpayer =>
          val cisId = taxpayer.uniqueId.trim
          if (cisId.isEmpty) {
            Future.failed(new RuntimeException("Empty cisId (uniqueId) returned from /cis/taxpayer"))
          } else {
            val contractorName = taxpayer.schemeName.getOrElse("")
            val employerRef    = s"${taxpayer.taxOfficeNumber}/${taxpayer.taxOfficeRef}"
            val utr            = taxpayer.utr.getOrElse("")
            for {
              ua1 <- Future.fromTry(ua.set(CisIdPage, cisId))
              ua2 <- Future.fromTry(ua1.set(ContractorNamePage, contractorName))
              ua3 <- Future.fromTry(ua2.set(EmployerReferencePage, employerRef))
              ua4 <- Future.fromTry(ua3.set(UniqueTaxReferencePage, utr))
              _   <- sessionRepository.set(ua4)
            } yield (cisId, ua4)
          }
        }
    }

  def refreshAndStoreAgentClients(
    userAnswers: UserAnswers
  )(using HeaderCarrier): Future[(List[CisTaxpayerSearchResult], UserAnswers)] =
    for {
      clients        <- cisConnector.getAllClients
      updatedAnswers <- Future.fromTry(userAnswers.set(AgentClientsPage, clients))
      _              <- sessionRepository.set(updatedAnswers)
    } yield (clients, updatedAnswers)

  def resolveAndStoreAgentClients(
    userAnswers: UserAnswers
  )(using HeaderCarrier): Future[(List[CisTaxpayerSearchResult], UserAnswers)] =
    userAnswers.get(AgentClientsPage) match {
      case Some(clientList) => Future.successful((clientList, userAnswers))
      case None             =>
        logger.info("[resolveAndStoreAgentClients] cache-miss: fetching agent clients from backend")
        refreshAndStoreAgentClients(userAnswers)
    }

  def getAgentLandingData(
    uniqueId: String,
    ua: UserAnswers,
    userId: String
  )(using HeaderCarrier): Future[AgentLandingViewModel] =
    ua.get(AgentClientsPage) match {
      case None =>
        Future.failed(new RuntimeException("AgentClientsPage missing in UserAnswers"))

      case Some(clients) =>
        clients.find(_.uniqueId == uniqueId) match {
          case None =>
            Future.failed(new RuntimeException(s"Client with uniqueId=$uniqueId not found in AgentClientsPage"))

          case Some(client) =>
            cisConnector.getAgentClientTaxpayer(client.taxOfficeNumber, client.taxOfficeRef).flatMap { taxpayer =>
              val utrOpt        = taxpayer.utr
              val updatedClient = client.copy(utr = utrOpt)
              val updatedList   =
                clients.map(c => if (c.uniqueId == client.uniqueId) updatedClient else c)

              val agentClient =
                AgentClientData(client.uniqueId, client.taxOfficeNumber, client.taxOfficeRef, client.schemeName)

              for {
                updatedUa <- Future.fromTry(ua.set(AgentClientsPage, updatedList))
                _         <- sessionRepository.set(updatedUa)
                _         <- cisConnector.saveAgentClient(userId, agentClient)
              } yield AgentLandingViewModel(
                schemeName = updatedClient.schemeName.getOrElse(""),
                employerRef = s"${updatedClient.taxOfficeNumber}/${updatedClient.taxOfficeRef}"
              )
            }
        }
    }

  def getClientByEmployerReference(
    taxOfficeNumber: String,
    taxOfficeRef: String
  )(implicit hc: HeaderCarrier): Future[CisTaxpayer] =
    cisConnector.getAgentClientTaxpayer(taxOfficeNumber, taxOfficeRef)

  def getUnsubmittedMonthlyReturns(instanceId: String)(implicit
    hc: HeaderCarrier
  ): Future[UnsubmittedMonthlyReturnsResponse] =
    cisConnector.getUnsubmittedMonthlyReturns(instanceId)

  def getUnsubmittedMonthlyReturnRows(instanceId: String)(implicit
    hc: HeaderCarrier,
    lang: Lang
  ): Future[Seq[IncompleteReturnsRowViewModel]] =
    getUnsubmittedMonthlyReturnRows(instanceId, instanceScoped = false)

  def getUnsubmittedMonthlyReturnRowsForInstance(instanceId: String)(implicit
    hc: HeaderCarrier,
    lang: Lang
  ): Future[Seq[IncompleteReturnsRowViewModel]] =
    getUnsubmittedMonthlyReturnRows(instanceId, instanceScoped = true)

  private def getUnsubmittedMonthlyReturnRows(instanceId: String, instanceScoped: Boolean)(implicit
    hc: HeaderCarrier,
    lang: Lang
  ): Future[Seq[IncompleteReturnsRowViewModel]] =
    for {
      unsubmitted <- getUnsubmittedMonthlyReturns(instanceId)
      submitted   <- getSubmittedMonthlyReturns(instanceId)
    } yield unsubmitted.unsubmittedCisReturns
      .sortBy(r => (r.taxYear, r.taxMonth))
      .reverse
      .map { r =>
        val originalReturn      =
          submitted.monthlyReturns.find(_.supersededBy.contains(r.monthlyReturnId))
        val isOriginalNilReturn =
          originalReturn.exists(_.nilReturnIndicator.equalsIgnoreCase("Nil"))
        IncompleteReturnsRowViewModel(
          returnPeriodEnd = buildReturnPeriodEnd(r.taxMonth, r.taxYear),
          returnType = r.returnType,
          lastUpdate = formatLastUpdate(r.lastUpdate),
          status = r.status,
          action = buildActions(instanceId, r, isOriginalNilReturn, instanceScoped),
          amendment = r.amendment
        )
      }

  def getSubmittedTaxYears(instanceId: String)(implicit
    hc: HeaderCarrier
  ): Future[Seq[(Int, Int)]] = cisConnector.getSubmittedMonthlyReturns(instanceId).map { response =>
    (for {
      monthlyReturn <- response.monthlyReturns
      taxDate        = LocalDate.of(monthlyReturn.taxYear, monthlyReturn.taxMonth, 5)
      taxYearStart   = if (taxDate.isBefore(LocalDate.of(monthlyReturn.taxYear, 4, 6)))
                         LocalDate.of(monthlyReturn.taxYear - 1, 4, 6)
                       else
                         LocalDate.of(monthlyReturn.taxYear, 4, 6)
      taxYearEnd     = taxYearStart.plusYears(1)
      taxYearString  = s"${taxYearStart.getYear} to ${taxYearEnd.getYear}"
    } yield (taxYearStart.getYear, taxYearEnd.getYear)).distinct.sorted
  }

  def getSubmittedMonthlyReturns(instanceId: String)(implicit
    hc: HeaderCarrier
  ): Future[SubmittedReturnsData] =
    cisConnector.getSubmittedMonthlyReturns(instanceId)

  def getVerificationRequestDetail(instanceId: String, verificationNumber: String)(implicit
    hc: HeaderCarrier
  ): Future[VerificationRequestDetailData] =
    cisConnector.getVerificationRequestDetail(instanceId, verificationNumber)

  def buildReturnsLandingContext(
    instanceId: String,
    userAnswers: UserAnswers,
    isAgent: Boolean
  )(using hc: HeaderCarrier): Future[Option[ReturnsLandingContext]] = {
    val contractorNameOpt: Option[String] =
      if (isAgent) {
        for {
          clients <- userAnswers.get(AgentClientsPage)
          client  <- clients.find(_.uniqueId == instanceId)
          name    <- client.schemeName
        } yield name
      } else {
        userAnswers.get(ContractorNamePage)
      }

    val linksOpt: Option[(String, String, String)] =
      if (isAgent) {
        for {
          clients <- userAnswers.get(AgentClientsPage)
          client  <- clients.find(_.uniqueId == instanceId)
        } yield (
          appConfig.fileStandardReturnUrl(instanceId),
          appConfig.fileNilReturnUrl(instanceId),
          controllers.agent.routes.AgentLandingController.onPageLoad(instanceId).url
        )
      } else {
        Some(
          (
            appConfig.fileStandardReturnUrl(instanceId),
            appConfig.fileNilReturnUrl(instanceId),
            controllers.contractor.routes.ContractorLandingController.onPageLoad().url
          )
        )
      }

    (contractorNameOpt, linksOpt) match {
      case (Some(name), Some((standardLink, nilLink, returnToHomeLink))) =>
        Future.successful(Some(ReturnsLandingContext(name, standardLink, nilLink, returnToHomeLink)))
      case _                                                             =>
        Future.successful(None)
    }
  }

  def checkUnsubmittedMonthlyReturnDeletion(ua: UserAnswers, monthlyReturnId: Long)(implicit
    hc: HeaderCarrier
  ): Future[UnsubmittedMonthlyReturnDeletionStatus] =
    ua.get(CisIdPage) match {
      case Some(instanceId) => checkUnsubmittedMonthlyReturnDeletion(instanceId, monthlyReturnId)
      case None             =>
        logger.error("[checkUnsubmittedMonthlyReturnDeletion] missing instanceId in user answers")
        Future.failed(new RuntimeException("Missing instanceId in user answers"))
    }

  def checkUnsubmittedMonthlyReturnDeletion(instanceId: String, monthlyReturnId: Long)(implicit
    hc: HeaderCarrier
  ): Future[UnsubmittedMonthlyReturnDeletionStatus] =
    getUnsubmittedMonthlyReturns(instanceId).map { response =>
      response.unsubmittedCisReturns
        .find(_.monthlyReturnId == monthlyReturnId) match {
        case Some(record) if record.deletable => Deletable(record)
        case _                                => NotDeletable
      }
    }

  def deleteUnsubmittedMonthlyReturn(ua: UserAnswers, returnToDelete: UnsubmittedMonthlyReturnsRow)(implicit
    hc: HeaderCarrier
  ): Future[Unit] =
    ua.get(CisIdPage) match {
      case Some(instanceId) => deleteUnsubmittedMonthlyReturn(instanceId, returnToDelete)
      case _                =>
        logger.error(s"[deleteUnsubmittedMonthlyReturn] missing instanceId in user answers")
        Future.failed(new RuntimeException("Missing instanceId in user answers"))
    }

  def deleteUnsubmittedMonthlyReturn(instanceId: String, returnToDelete: UnsubmittedMonthlyReturnsRow)(implicit
    hc: HeaderCarrier
  ): Future[Unit] =
    cisConnector.deleteUnsubmittedMonthlyReturn(
      DeleteUnsubmittedMonthlyReturnRequest(
        instanceId = instanceId,
        taxYear = returnToDelete.taxYear,
        taxMonth = returnToDelete.taxMonth,
        amendment = returnToDelete.amendment.getOrElse("N")
      )
    )

  def getSubmittedMonthlyReturnsData(instanceId: String, taxYear: Int, taxMonth: Int, amendment: String)(implicit
    hc: HeaderCarrier
  ): Future[GetSubmittedMonthlyReturnsDataResponse] =
    cisConnector.getSubmittedMonthlyReturnsData(
      GetSubmittedMonthlyReturnsDataRequest(instanceId, taxYear, taxMonth, amendment)
    )

  def removeClient(uniqueId: String, ua: UserAnswers)(implicit hc: HeaderCarrier): Future[Unit] =
    ua.get(AgentClientsPage).flatMap(_.find(_.uniqueId == uniqueId)) match {
      case Some(client) =>
        cisConnector.removeClient(RemoveAgentClientRequest(client.taxOfficeNumber, client.taxOfficeRef))
      case _            =>
        logger.error(s"[removeClient] missing AgentClientsPage in user answers")
        Future.failed(new RuntimeException("Missing AgentClientsPage in user answers"))
    }

  private def buildReturnPeriodEnd(taxMonth: Int, taxYear: Int)(implicit lang: Lang): String =
    YearMonth.of(taxYear, taxMonth).format(DateTimeFormats.monthYearFormat())

  private def formatLastUpdate(lastUpdate: Option[LocalDateTime])(implicit lang: Lang): String =
    lastUpdate match {
      case Some(dateTime) => dateTime.toLocalDate.format(DateTimeFormats.shortDateFormat())
      case None           => ""
    }

  private def buildActions(
    instanceId: String,
    row: UnsubmittedMonthlyReturnsRow,
    isOriginalNilReturn: Boolean,
    instanceScoped: Boolean
  ): Seq[ActionLinkViewModel] = {
    val isDeletable = row.deletable
    val isAmendment = row.amendment.exists(_.equals("Y"))

    row.status match {
      case StatusViewModel.InProgress =>
        Seq(
          ActionLinkViewModel(
            textKey = "incompleteReturns.action.continue",
            href = if (instanceScoped) {
              controllers.history.routes.IncompleteReturnsController
                .onContinueRedirectForInstance(instanceId, row.monthlyReturnId)
                .url
            } else if (isAmendment) {
              if (appConfig.multiTabEnabled)
                appConfig.continueAmendReturnJourneyMultiTabUrl(
                  instanceId,
                  row.taxYear.toString,
                  row.taxMonth.toString,
                  isOriginalNilReturn = isOriginalNilReturn
                )
              else
                appConfig.continueAmendReturnJourneyUrl(
                  instanceId,
                  row.taxYear.toString,
                  row.taxMonth.toString,
                  isOriginalNilReturn = isOriginalNilReturn
                )
            } else {
              controllers.history.routes.IncompleteReturnsController
                .onContinueRedirect(row.monthlyReturnId)
                .url
            },
            hiddenTextKey = Some("incompleteReturns.action.continue.hidden")
          ),
          ActionLinkViewModel(
            textKey = "incompleteReturns.action.delete",
            href = if (isDeletable && instanceScoped) {
              controllers.history.routes.IncompleteReturnsController
                .onDeleteRedirectForInstance(instanceId, row.monthlyReturnId)
                .url
            } else if (isDeletable) {
              controllers.history.routes.IncompleteReturnsController
                .onDeleteRedirect(row.monthlyReturnId)
                .url
            } else {
              controllers.routes.JourneyRecoveryController
                .onPageLoad(
                  instanceId = Option.when(instanceScoped)(instanceId)
                )
                .url
            },
            hiddenTextKey = Some("incompleteReturns.action.delete.hidden")
          )
        )

      case StatusViewModel.AwaitingConfirmation =>
        Seq(
          ActionLinkViewModel(
            textKey = "incompleteReturns.action.view",
            href = appConfig.submissionInProgressUrl(instanceId),
            hiddenTextKey = Some("incompleteReturns.action.view.hidden")
          )
        )

      case StatusViewModel.Unsuccessful =>
        Seq(
          ActionLinkViewModel(
            textKey = "incompleteReturns.action.view",
            href = appConfig.submissionUnsuccessfulCannotResubmitUrl(instanceId),
            hiddenTextKey = Some("incompleteReturns.action.view.hidden")
          )
        )

      case _ =>
        Seq.empty
    }
  }

  def updateClient(uniqueId: String, ua: UserAnswers, clientRef: String)(implicit hc: HeaderCarrier): Future[Unit] =
    ua.get(AgentClientsPage) match {
      case None          =>
        logger.error(s"[updateClient] AgentClientsPage not found in user answers")
        Future.failed(new RuntimeException("AgentClientsPage not found in user answers"))
      case Some(clients) =>
        clients.find(_.uniqueId == uniqueId) match {
          case Some(client) =>
            cisConnector.updateClient(UpdateAgentClientRequest(client.taxOfficeNumber, client.taxOfficeRef, clientRef))
          case None         =>
            logger.error(s"[updateClient] no client found with uniqueId $uniqueId in AgentClientsPage")
            Future.failed(new RuntimeException(s"No client found with uniqueId $uniqueId in AgentClientsPage"))
        }
    }
}
