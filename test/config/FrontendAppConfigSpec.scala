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

import base.SpecBase
import play.api.Application
import play.api.i18n.Lang
import play.api.mvc.RequestHeader
import play.api.test.FakeRequest

class FrontendAppConfigSpec extends SpecBase {

  "FrontendAppConfig" - {
    "must contain correct values for the provided configuration" in new Setup {
      appConfig.appName mustBe "cis-manage-frontend"

      appConfig.loginUrl mustBe "http://localhost:9949/auth-login-stub/gg-sign-in"
      appConfig.loginContinueUrl mustBe "http://localhost:6996/construction-industry-scheme/management"
      appConfig.signOutUrl mustBe "http://localhost:9553/bas-gateway/sign-out-without-state"

      appConfig.govUkCISGuidanceUrl mustBe "https://www.gov.uk/what-is-the-construction-industry-scheme"
      appConfig.commercialSoftwareSuppliersUrl mustBe
        "https://www.gov.uk/government/publications/construction-industry-scheme-cis-commercial-software-suppliers"
      appConfig.technicalSupportWithHmrcOnlineServicesUrl mustBe
        "https://www.gov.uk/find-hmrc-contacts/technical-support-with-hmrc-online-services"
      appConfig.registerAsAProfessionalTaxAgentWithHmrcUrl mustBe
        "https://www.gov.uk/guidance/find-out-how-to-register-as-a-professional-tax-agent-with-hmrc"
      appConfig.taxAgentsAndAdvisorsAuthorisationFormsUrl mustBe
        "https://www.gov.uk/government/collections/tax-agents-and-advisors-authorisation-forms"

      appConfig.cisContractorsGuidanceUrl mustBe
        "https://www.gov.uk/government/publications/construction-industry-scheme-cis-340/construction-industry-scheme-a-guide-for-contractors-and-subcontractors-cis-340"
      appConfig.cisUpdatesUrl mustBe
        "https://www.gov.uk/guidance/help-and-support-for-the-construction-industry-scheme"
      appConfig.cisMoreInformationUrl mustBe
        "https://www.gov.uk/browse/business/construction-property-management"

      appConfig.cisHelpWhatIsUrl mustBe "https://www.gov.uk/what-is-the-construction-industry-scheme"
      appConfig.cisHelpMonthlyUrl mustBe "https://www.gov.uk/what-you-must-do-as-a-cis-contractor/file-your-monthly-returns#guide-contents"
      appConfig.cisHelp340Url mustBe
        "https://www.gov.uk/what-you-must-do-as-a-cis-contractor/file-your-monthly-returns#penalties-for-late-returns"
      appConfig.cisHelpWhatYouMustDoAsContractor mustBe
        "https://www.gov.uk/what-you-must-do-as-a-cis-contractor"
      appConfig.returnToHomeUrl mustBe "http://localhost:6996/construction-industry-scheme/management"

      appConfig.contractorLandingWhatIsUrl mustBe "https://www.gov.uk/government/publications/construction-industry-scheme-cis-340/construction-industry-scheme-a-guide-for-contractors-and-subcontractors-cis-340"
      appConfig.contractorLandingGuidanceUrl mustBe "https://www.gov.uk/pay-paye-tax"
      appConfig.contractorLandingPenaltiesUrl mustBe "https://www.gov.uk/government/publications/compliance-checks-penalties-if-you-dont-file-construction-industry-scheme-returns-on-time-ccfs18b/penalties-for-failure-to-file-returns-on-time-the-construction-industry-scheme-cis-ccfs18b"

      appConfig.hmrcOnlineServiceDeskUrl mustBe
        "https://www.gov.uk/find-hmrc-contacts/technical-support-with-hmrc-online-services"
      appConfig.payeCisForAgentsOnlineService mustBe "https://www.gov.uk/guidance/payecis-for-agents-online-service"
      appConfig.hmrcContactCISUrl mustBe "https://www.gov.uk/government/organisations/hm-revenue-customs/contact/construction-industry-scheme"

      appConfig.timeout mustBe 900
      appConfig.countdown mustBe 120
      appConfig.cacheTtl mustBe 900L
    }
  }

  "cisOrgAppealUrl" - {

    "must build the URL with tax office number and reference interpolated" in new Setup {
      appConfig.cisOrgAppealUrl(taxOfficeNumber = "163", taxOfficeReference = "AB0063") mustBe
        "http://localhost:8081/pas/cis/org/163/AB0063/appeal"
    }

    "must left-pad a tax office number that has lost its leading zeros" in new Setup {
      appConfig.cisOrgAppealUrl(taxOfficeNumber = "68", taxOfficeReference = "RZ87245") mustBe
        "http://localhost:8081/pas/cis/org/068/RZ87245/appeal"
      appConfig.cisOrgAppealUrl(taxOfficeNumber = "5", taxOfficeReference = "RZ87245") mustBe
        "http://localhost:8081/pas/cis/org/005/RZ87245/appeal"
    }
  }

  "cisOrgGenericNoticesUrl" - {

    "must build the URL with tax office number and reference interpolated" in new Setup {
      appConfig.cisOrgGenericNoticesUrl(taxOfficeNumber = "163", taxOfficeReference = "AB0063") mustBe
        "http://localhost:8080/notice-view/cis/org/163/AB0063/generic-notices"
    }

    "must left-pad a tax office number that has lost its leading zeros" in new Setup {
      appConfig.cisOrgGenericNoticesUrl(taxOfficeNumber = "68", taxOfficeReference = "RZ87245") mustBe
        "http://localhost:8080/notice-view/cis/org/068/RZ87245/generic-notices"
    }
  }

  "feedbackUrl" - {
    "must include contact-frontend host and request back url" in new Setup {
      implicit val request: RequestHeader = FakeRequest("GET", "/some-path")

      appConfig.feedbackUrl mustBe
        "http://localhost:9250/contact/beta-feedback?service=construction-industry-scheme&backUrl=http://localhost:6996/some-path"
    }
  }

  "exitSurveyUrl" - {
    "must be built from feedback-frontend service base URL" in new Setup {
      appConfig.exitSurveyUrl mustBe "http://localhost:9514/feedback/construction-industry-scheme"
    }
  }

  "languageMap" - {
    "must contain English and Welsh language codes" in new Setup {
      val map = appConfig.languageMap

      map.keys must contain allOf ("en", "cy")
      map("en") mustBe Lang("en")
      map("cy") mustBe Lang("cy")
    }
  }

  "languageTranslationEnabled" - {
    "must reflect the configured feature flag" in new Setup {
      appConfig.languageTranslationEnabled mustBe true
    }
  }

  "fileStandardReturnUrl" - {

    "must build the base URL from cis-contractor-frontend and the final validation file monthly return path" in new Setup {
      appConfig.fileStandardReturnUrl mustBe
        "http://localhost:6998/construction-industry-scheme/final-validations/file-monthly-return"
    }

    "must build the same final validation URL when an instanceId is provided" in new Setup {
      val url: String = appConfig.fileStandardReturnUrl(instanceId = "inst+id?=x")

      url mustBe "http://localhost:6998/construction-industry-scheme/final-validations/file-monthly-return"
    }
  }

  "fileNilReturnUrl" - {

    "must build the base URL from cis-contractor-frontend and the final validation file nil return path" in new Setup {
      appConfig.fileNilReturnUrl mustBe
        "http://localhost:6998/construction-industry-scheme/final-validations/file-nil-return"
    }

    "must build the same final validation URL when an instanceId is provided" in new Setup {
      val url: String = appConfig.fileNilReturnUrl(instanceId = "inst+id?=x")

      url mustBe "http://localhost:6998/construction-industry-scheme/final-validations/file-nil-return"
    }
  }

  "confirmAmendmentUrl" - {

    "must build a URL with handoffId query param" in new Setup {
      val url: String = appConfig.confirmAmendmentUrl(
        handoffId = "28c831a4-8723-4180-b625-a6d10706899f"
      )

      url mustBe
        "http://localhost:6993/construction-industry-scheme/manage-cis-return/amend-monthly-return/confirm-amendments" +
        "?handoffId=28c831a4-8723-4180-b625-a6d10706899f"
    }
  }

  "authoriseClientRequestUrl" - {

    "must build the URL using the agent code" in new Setup {
      appConfig.authoriseClientRequestUrl("123456789") mustBe
        "http://localhost:8095/account/authorise-client/agent/123456789/request"
    }
  }

  "contractor details and subcontractor URLs" - {

    "must contain the contractor details introduction URL" in new Setup {
      appConfig.contractorDetailsIntroductionUrl mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/introduction"
    }

    "must build the legacy contractor details management URL when multi-tab is disabled" in {
      val appConfig = configWithMultiTab(false)
      appConfig.contractorDetailsManagementUrl("CIS-123") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage"
      appConfig.contractorDetailsManagementUrlFor("CIS-123", "subcontractors") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage?target=subcontractors"
      appConfig.contractorDetailsManagementUrlFor("CIS-123", "contractorDetails") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage"
    }

    "must build the per-client start URL when multi-tab is enabled" in {
      val appConfig = configWithMultiTab(true)
      appConfig.contractorDetailsManagementUrl("CIS-123") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage/start/CIS-123"
      appConfig.contractorDetailsManagementUrlFor("CIS-123", "subcontractors") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage/start/CIS-123?target=subcontractors"
      appConfig.contractorDetailsManagementUrlFor("CIS-123", "contractorDetails") mustBe
        "http://localhost:6998/construction-industry-scheme/contractor-details/manage/start/CIS-123"
    }

    "must contain the type of subcontractor URL" in new Setup {
      appConfig.cisTypeOfSubcontractorUrl mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor"
    }

    "must keep the legacy add URL when multi-tab is disabled" in {
      val appConfig = configWithMultiTab(false)
      appConfig.addSubcontractorUrl("CIS-123") mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor"
    }

    "must build the per-client add start URL when multi-tab is enabled" in {
      val appConfig = configWithMultiTab(true)
      appConfig.addSubcontractorUrl("CIS-123") mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor/add/type-of-subcontractor/start/CIS-123"
    }

    "must contain the verify subcontractor URL" in new Setup {
      appConfig.cisVerifySubcontractorUrl mustBe
        "http://localhost:6998/construction-industry-scheme/final-validations/verify-subcontractors"
    }

    "must contain the check verification results URL" in new Setup {
      appConfig.cisCheckVerificationResultsUrl mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor/verify/check-results"
    }
  }

  "must contain the splitter configuration" in new Setup {
    appConfig.useRateLimitedAllowList mustBe false
    appConfig.splitterServiceName mustBe "cis-manage-frontend"
    appConfig.splitterAllowListName mustBe "cis-private-beta-2026"
    appConfig.legacyCisServiceCoreUrl mustBe "/construction-ind-legacy"
    appConfig.legacyCisServiceFilingUrl mustBe "/cis-file-legacy"
  }

  private def configWithMultiTab(enabled: Boolean): FrontendAppConfig =
    applicationBuilder()
      .configure("features.multi-tab-enabled" -> enabled)
      .build()
      .injector
      .instanceOf[FrontendAppConfig]

  trait Setup {
    val app: Application             = applicationBuilder().build()
    val appConfig: FrontendAppConfig = app.injector.instanceOf[FrontendAppConfig]
  }
}
