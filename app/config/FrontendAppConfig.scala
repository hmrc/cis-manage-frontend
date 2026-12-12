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

package config

import com.google.inject.{Inject, Singleton}
import play.api.Configuration
import play.api.i18n.Lang
import play.api.mvc.RequestHeader

@Singleton
class FrontendAppConfig @Inject() (configuration: Configuration) {

  lazy val host: String    = configuration.get[String]("host")
  lazy val appName: String = configuration.get[String]("appName")

  private lazy val contactHost                  = configuration.get[String]("contact-frontend.host")
  private lazy val contactFormServiceIdentifier = configuration.get[String]("contact-frontend.serviceId")

  def feedbackUrl(implicit request: RequestHeader): String =
    s"$contactHost/contact/beta-feedback?service=$contactFormServiceIdentifier&backUrl=${host + request.uri}"

  lazy val loginUrl: String                                   = configuration.get[String]("urls.login")
  lazy val loginContinueUrl: String                           = configuration.get[String]("urls.loginContinue")
  lazy val signOutUrl: String                                 = configuration.get[String]("urls.signOut")
  lazy val govUkCISGuidanceUrl: String                        = configuration.get[String]("urls.govUkCISGuidance")
  lazy val commercialSoftwareSuppliersUrl: String             = configuration.get[String]("urls.commercialSoftwareSuppliers")
  lazy val cisContractorsGuidanceUrl: String                  = configuration.get[String]("urls.cisContractorsGuidance")
  lazy val cisUpdatesUrl: String                              = configuration.get[String]("urls.cisUpdates")
  lazy val cisMoreInformationUrl: String                      = configuration.get[String]("urls.cisMoreInformation")
  lazy val technicalSupportWithHmrcOnlineServicesUrl: String  =
    configuration.get[String]("urls.technicalSupportWithHmrcOnlineServices")
  lazy val registerAsAProfessionalTaxAgentWithHmrcUrl: String =
    configuration.get[String]("urls.registerAsAProfessionalTaxAgentWithHmrc")
  lazy val taxAgentsAndAdvisorsAuthorisationFormsUrl: String  =
    configuration.get[String]("urls.taxAgentsAndAdvisorsAuthorisationForms")
  lazy val returnToHomeUrl: String                            = configuration.get[String]("urls.returnToHome")
  lazy val cisHelpWhatIsUrl: String                           = configuration.get[String]("urls.cis-help-what-is")
  lazy val cisHelpMonthlyUrl: String                          = configuration.get[String]("urls.cis-help-monthly")
  lazy val cisHelp340Url: String                              = configuration.get[String]("urls.cis-help-340")
  lazy val cisHelpWhatYouMustDoAsContractor: String           =
    configuration.get[String]("urls.cis-help-what-you-must-do-as-a-contractor")
  lazy val hmrcOnlineServiceDeskUrl: String                   = configuration.get[String]("urls.hmrcOnlineServiceDesk")
  lazy val payeCisForAgentsOnlineService: String              = configuration.get[String]("urls.payeCisForAgentsOnlineService")
  lazy val hmrcContactCISUrl: String                          = configuration.get[String]("urls.hmrcContactCIS")
  private val exitSurveyBaseUrl: String                       = configuration.get[Service]("microservice.services.feedback-frontend").baseUrl
  lazy val exitSurveyUrl: String                              = s"$exitSurveyBaseUrl/feedback/construction-industry-scheme"
  lazy val cisFeedbackSurveyUrl: String                       = s"$exitSurveyBaseUrl/feedback/construction-industry-scheme"

  lazy val hmrcServicesAgentUrl: String = configuration.get[String]("urls.hmrcServicesAgent")
  lazy val hmrcServicesOrgUrl: String   = configuration.get[String]("urls.hmrcServicesOrg")

  lazy val userResearchUrl: String                = configuration.get[String]("urls.userResearchUrl")
  lazy val showUserResearchBannerEnabled: Boolean = configuration.get[Boolean]("features.user-research-banner-enabled")

  lazy val languageTranslationEnabled: Boolean = configuration.get[Boolean]("features.welsh-translation")

  lazy val multiTabEnabled: Boolean = configuration.get[Boolean]("features.multi-tab-enabled")

  lazy val useRateLimitedAllowList: Boolean  = configuration.get[Boolean]("features.use-rate-limited-allow-list")
  lazy val splitterServiceName: String       = configuration.get[String]("splitter.service-name")
  lazy val splitterAllowListName: String     = configuration.get[String]("splitter.allow-list-name")
  lazy val legacyCisServiceCoreUrl: String   = configuration.get[String]("urls.legacyCisServiceCore")
  lazy val legacyCisServiceFilingUrl: String = configuration.get[String]("urls.legacyCisServiceFiling")

  lazy val contactHMRCUrl: String                      = configuration.get[String]("urls.contactHMRC")
  lazy val constructionIndustryAgentAccountUrl: String =
    configuration.get[String]("urls.constructionIndustryAgentAccount")
  lazy val constructionIndustryOrgAccountUrl: String   = configuration.get[String]("urls.constructionIndustryOrgAccount")

  def languageMap: Map[String, Lang] = Map(
    "en" -> Lang("en"),
    "cy" -> Lang("cy")
  )

  lazy val timeout: Int   = configuration.get[Int]("timeout-dialog.timeout")
  lazy val countdown: Int = configuration.get[Int]("timeout-dialog.countdown")

  lazy val cacheTtl: Long = configuration.get[Int]("mongodb.timeToLiveInSeconds")

  lazy val contractorLandingWhatIsUrl: String    = configuration.get[String]("urls.cisGuideUrl")
  lazy val contractorLandingGuidanceUrl: String  = configuration.get[String]("urls.cisPayEmployerPayeUrl")
  lazy val contractorLandingPenaltiesUrl: String = configuration.get[String]("urls.cisCheckPenaltiesUrl")

  private lazy val cisFrontendBaseUrl: String                       = configuration.get[String]("cis-frontend.host")
  private lazy val pasBaseUrl: String                               = configuration.get[String]("microservice.services.pas.baseUrl")
  private lazy val noticeViewerBaseUrl: String                      =
    configuration.get[String]("microservice.services.notice-viewer.baseUrl")
  private lazy val portalAccountBaseUrl: String                     = configuration.get[String]("portal-account.host")
  private lazy val continueReturnJourneyPath: String                = configuration.get[String]("urls.continueReturnJourney")
  private lazy val continueAmendReturnJourneyPath: String           = configuration.get[String]("urls.continueAmendReturnJourney")
  private lazy val continueReturnJourneyMultiTabPath: String        =
    configuration.get[String]("urls.continueReturnJourneyMultiTab")
  private lazy val continueAmendReturnJourneyMultiTabPath: String   =
    configuration.get[String]("urls.continueAmendReturnJourneyMultiTab")
  private lazy val confirmAmendmentPath: String                     = configuration.get[String]("urls.confirmAmendment")
  private lazy val confirmAmendmentMultiTabPath: String             = configuration.get[String]("urls.confirmAmendmentMultiTab")
  private lazy val submissionInProgressPath: String                 = configuration.get[String]("urls.submissionInProgress")
  private lazy val submissionUnsuccessfulCannotResubmitPath: String =
    configuration.get[String]("urls.submissionUnsuccessfulCannotResubmit")
  private lazy val authoriseClientRequestPath: String               = configuration.get[String]("urls.authoriseClientRequest")
  private lazy val cisOrgAppealPath: String                         = configuration.get[String]("urls.cisOrgAppeal")
  private lazy val cisOrgGenericNoticesPath: String                 = configuration.get[String]("urls.cisOrgGenericNotices")

  private val cisContractorFrontendBaseUrl: String =
    configuration.get[String]("microservice.services.cis-contractor-frontend.baseUrl")

  def fileStandardReturnUrl: String =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.finalValidationFileMonthlyReturn")}"

  def fileStandardReturnUrl(instanceId: String): String =
    if multiTabEnabled then s"$fileStandardReturnUrl/$instanceId"
    else fileStandardReturnUrl

  def fileNilReturnUrl: String =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.finalValidationFileNilReturn")}"

  def fileNilReturnUrl(instanceId: String): String =
    if multiTabEnabled then s"$fileNilReturnUrl/$instanceId"
    else fileNilReturnUrl

  def continueReturnJourneyUrl(instanceId: String, taxYear: String, taxMonth: String): String =
    s"$cisFrontendBaseUrl$continueReturnJourneyPath" +
      s"?instanceId=$instanceId&taxYear=$taxYear&taxMonth=$taxMonth"

  def continueAmendReturnJourneyUrl(
    instanceId: String,
    taxYear: String,
    taxMonth: String,
    isOriginalNilReturn: Boolean
  ): String =
    s"$cisFrontendBaseUrl$continueAmendReturnJourneyPath" +
      s"?instanceId=$instanceId&taxYear=$taxYear&taxMonth=$taxMonth&isOriginalNilReturn=$isOriginalNilReturn"

  // Multi-tab
  def continueReturnJourneyMultiTabUrl(instanceId: String, taxYear: String, taxMonth: String): String =
    s"$cisFrontendBaseUrl$continueReturnJourneyMultiTabPath" +
      s"?instanceId=$instanceId&taxYear=$taxYear&taxMonth=$taxMonth"

  def continueAmendReturnJourneyMultiTabUrl(
    instanceId: String,
    taxYear: String,
    taxMonth: String,
    isOriginalNilReturn: Boolean
  ): String =
    s"$cisFrontendBaseUrl$continueAmendReturnJourneyMultiTabPath" +
      s"?instanceId=$instanceId&taxYear=$taxYear&taxMonth=$taxMonth&isOriginalNilReturn=$isOriginalNilReturn"

  def confirmAmendmentUrl(handoffId: String): String =
    s"$cisFrontendBaseUrl$confirmAmendmentPath?handoffId=$handoffId"

  def confirmAmendmentMultiTabUrl(handoffId: String): String =
    s"$cisFrontendBaseUrl$confirmAmendmentMultiTabPath?handoffId=$handoffId"

  def submissionInProgressUrl(cisId: String): String = s"$cisFrontendBaseUrl$submissionInProgressPath?cisId=$cisId"

  def submissionUnsuccessfulCannotResubmitUrl(cisId: String): String =
    s"$cisFrontendBaseUrl$submissionUnsuccessfulCannotResubmitPath?cisId=$cisId"

  def authoriseClientRequestUrl(agentCode: String): String =
    s"$portalAccountBaseUrl${authoriseClientRequestPath.replace("{agentCode}", agentCode)}"

  // Tax office numbers are always 3 digits, but upstream data can drop leading zeros (e.g. "068" -> "68").
  private def padTaxOfficeNumber(taxOfficeNumber: String): String = {
    val trimmed = taxOfficeNumber.trim
    if (trimmed.nonEmpty && trimmed.length < 3 && trimmed.forall(_.isDigit)) trimmed.reverse.padTo(3, '0').reverse
    else trimmed
  }

  def cisOrgAppealUrl(taxOfficeNumber: String, taxOfficeReference: String): String =
    s"$pasBaseUrl${cisOrgAppealPath.replace("{taxOfficeNumber}", padTaxOfficeNumber(taxOfficeNumber)).replace("{taxOfficeReference}", taxOfficeReference)}"

  def cisOrgGenericNoticesUrl(taxOfficeNumber: String, taxOfficeReference: String): String =
    s"$noticeViewerBaseUrl${cisOrgGenericNoticesPath.replace("{taxOfficeNumber}", padTaxOfficeNumber(taxOfficeNumber)).replace("{taxOfficeReference}", taxOfficeReference)}"

  lazy val cisTypeOfSubcontractorUrl: String        =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.addSubcontractor")}"
  private lazy val addSubcontractorStartUrl: String =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.addSubcontractorStart")}"

  def addSubcontractorUrl(instanceId: String): String           =
    if (multiTabEnabled) s"$addSubcontractorStartUrl/$instanceId"
    else cisTypeOfSubcontractorUrl
  lazy val cisVerifySubcontractorUrl: String                    =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.cisVerifySubcontractor")}"
  lazy val cisCheckVerificationResultsUrl: String               =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.cisCheckVerificationResults")}"
  lazy val contractorDetailsIntroductionUrl: String             =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.contractorDetailsIntroduction")}"
  private lazy val contractorDetailsManagementLegacyUrl: String =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.contractorDetailsManagement")}"
  private lazy val contractorDetailsManagementStartUrl: String  =
    s"$cisContractorFrontendBaseUrl${configuration.get[String]("urls.contractorDetailsManagementStart")}"

  private val contractorDetailsTargetKeys = Set("manageYourCisReturn", "subcontractors")

  def contractorDetailsManagementUrl(instanceId: String): String =
    if (multiTabEnabled) s"$contractorDetailsManagementStartUrl/$instanceId"
    else contractorDetailsManagementLegacyUrl

  def contractorDetailsManagementUrlFor(instanceId: String, targetKey: String): String =
    if (contractorDetailsTargetKeys.contains(targetKey))
      s"${contractorDetailsManagementUrl(instanceId)}?target=$targetKey"
    else contractorDetailsManagementUrl(instanceId)

  def cisVerifySubcontractorUrlFor(instanceId: String): String =
    if (multiTabEnabled) s"$cisVerifySubcontractorUrl/$instanceId"
    else cisVerifySubcontractorUrl

  def cisCheckVerificationResultsUrlFor(instanceId: String): String =
    if (multiTabEnabled) s"$cisCheckVerificationResultsUrl/start/$instanceId"
    else cisCheckVerificationResultsUrl
}
