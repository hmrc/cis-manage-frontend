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

package controllers.subcontractors

import base.SpecBase
import config.FrontendAppConfig
import forms.subcontractors.SubcontractorsListFormProvider
import models.response.{GetSubcontractor, GetSubcontractorListResponse}
import models.{NormalMode, UserAnswers}
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.{any, anyBoolean, eq => eqTo}
import org.mockito.Mockito
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.mockito.MockitoSugar.mock
import pages.CisIdPage
import pages.subcontractors.SubcontractorListPage
import play.api.data.Form
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import play.twirl.api.Html
import viewmodels.govuk.PaginationFluency.PaginationViewModel
import viewmodels.subcontractors.{SubcontractorsListRow, TaxTreatment}
import views.html.subcontractors.SubcontractorsListView

import java.time.LocalDateTime
import scala.concurrent.ExecutionContext

class SubcontractorsListControllerSpec extends SpecBase with MockitoSugar {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private def stubView(mockView: SubcontractorsListView): Unit =
    when(
      mockView.apply(
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        any(),
        anyBoolean()
      )(any(), any())
    ).thenReturn(Html("Subcontractors List View"))

  private val subcontractors = Seq(
    GetSubcontractor(
      subcontractorId = 1L,
      utr = Some("1234567890"),
      pageVisited = None,
      partnerUtr = None,
      crn = None,
      firstName = Some("Alan"),
      nino = None,
      secondName = None,
      surname = Some("Smith"),
      partnershipTradingName = None,
      tradingName = None,
      subcontractorType = Some("soleTrader"),
      addressLine1 = None,
      addressLine2 = None,
      addressLine3 = None,
      addressLine4 = None,
      country = None,
      postcode = None,
      emailAddress = None,
      phoneNumber = None,
      mobilePhoneNumber = None,
      worksReferenceNumber = None,
      createDate = Some(LocalDateTime.of(2026, 4, 6, 10, 0)),
      lastUpdate = None,
      subbieResourceRef = Some(10L),
      matched = None,
      autoVerified = None,
      verified = Some("Y"),
      verificationNumber = Some("V000001"),
      taxTreatment = Some("Gross"),
      verificationDate = None,
      version = None,
      updatedTaxTreatment = None,
      lastMonthlyReturnDate = None,
      pendingVerifications = None
    ),
    GetSubcontractor(
      subcontractorId = 2L,
      utr = Some("9876543210"),
      pageVisited = None,
      partnerUtr = None,
      crn = None,
      firstName = Some("Brian"),
      nino = None,
      secondName = None,
      surname = Some("Jones"),
      partnershipTradingName = None,
      tradingName = None,
      subcontractorType = Some("soleTrader"),
      addressLine1 = None,
      addressLine2 = None,
      addressLine3 = None,
      addressLine4 = None,
      country = None,
      postcode = None,
      emailAddress = None,
      phoneNumber = None,
      mobilePhoneNumber = None,
      worksReferenceNumber = None,
      createDate = Some(LocalDateTime.of(2026, 5, 6, 10, 0)),
      lastUpdate = None,
      subbieResourceRef = Some(20L),
      matched = None,
      autoVerified = None,
      verified = Some("Y"),
      verificationNumber = Some("V000002"),
      taxTreatment = Some("Gross"),
      verificationDate = Some(
        LocalDateTime.of(2026, 5, 1, 0, 0)
      ),
      version = None,
      updatedTaxTreatment = None,
      lastMonthlyReturnDate = None,
      pendingVerifications = None
    )
  )

  private val listResponse = GetSubcontractorListResponse(
    subcontractors = subcontractors
  )

  private val cisId = "test-cis-id"
  private val mode  = NormalMode

  private def userAnswersWithMatchingCisId: UserAnswers =
    emptyUserAnswers
      .set(CisIdPage, cisId)
      .success
      .value

  private def userAnswersWithSubcontractors: UserAnswers =
    userAnswersWithMatchingCisId
      .set(SubcontractorListPage, listResponse)
      .success
      .value

  "SubcontractorsListController" - {

    "must return OK and display the subcontractors list view with default filters" in {
      val mockView = mock[SubcontractorsListView]

      stubView(mockView)

      val application = applicationBuilder(
        userAnswers = Some(userAnswersWithSubcontractors),
        additionalBindings = Seq(bind[SubcontractorsListView] toInstance mockView)
      ).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoad(cisId, mode).url
          )

        val result =
          route(application, request).value

        status(result) mustBe OK
        contentAsString(result) mustBe "Subcontractors List View"
        verify(mockView).apply(
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          eqTo(false)
        )(any(), any())
      }
    }

    "must return OK and display the subcontractors list view with search and filters applied" in {
      val mockView = mock[SubcontractorsListView]

      stubView(mockView)

      val application = applicationBuilder(
        userAnswers = Some(userAnswersWithSubcontractors),
        additionalBindings = Seq(bind[SubcontractorsListView] toInstance mockView)
      ).build()

      running(application) {
        val url =
          routes.SubcontractorsListController
            .onPageLoad(cisId, mode)
            .url

        val request =
          FakeRequest(
            GET,
            s"$url?searchTerm=Brian&verificationStatus=verified&taxTreatment=gross"
          )

        val result =
          route(application, request).value

        status(result) mustBe OK
        contentAsString(result) mustBe "Subcontractors List View"
        verify(mockView).apply(
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          any(),
          eqTo(false)
        )(any(), any())
      }
    }

    "must redirect to the selected page with filters preserved when pagination is submitted" in {
      val application = applicationBuilder(userAnswers = Some(userAnswersWithSubcontractors)).build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmit(cisId, mode).url
          ).withFormUrlEncodedBody(
            "gotoPage"           -> "2",
            "searchTerm"         -> "Alan",
            "verificationStatus" -> "verified",
            "taxTreatment"       -> "gross",
            "sortBy"             -> "name",
            "sortOrder"          -> "ascending"
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        val redirectUrl =
          redirectLocation(result).value

        redirectUrl must include(
          routes.SubcontractorsListController.onPageLoad(cisId, mode, 2).url
        )
        redirectUrl must include("searchTerm=Alan")
        redirectUrl must include("verificationStatus=verified")
        redirectUrl must include("taxTreatment=gross")
        redirectUrl must include("sortBy=name")
        redirectUrl must include("sortOrder=ascending")

        val redirectedRequest = FakeRequest(GET, redirectUrl)

        redirectedRequest.getQueryString("page") mustBe Some("2")
        redirectedRequest.getQueryString("searchTerm") mustBe Some("Alan")
      }
    }

    "must redirect to page 1 when gotoPage is not submitted" in {
      val application = applicationBuilder(userAnswers = Some(userAnswersWithSubcontractors)).build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmit(cisId, mode).url
          ).withFormUrlEncodedBody(
            "searchTerm"         -> "Alan",
            "verificationStatus" -> "verified",
            "taxTreatment"       -> "gross",
            "sortBy"             -> "name",
            "sortOrder"          -> "ascending"
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        val redirectUrl =
          redirectLocation(result).value

        redirectUrl must include(
          routes.SubcontractorsListController.onPageLoad(cisId, mode).url
        )
        redirectUrl must include("searchTerm=Alan")
        redirectUrl must include("verificationStatus=verified")
        redirectUrl must include("taxTreatment=gross")
        redirectUrl must include("sortBy=name")
        redirectUrl must include("sortOrder=ascending")
      }
    }

    "must load this client's list when the saved list is missing" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoad(cisId, mode).url
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.GetSubcontractorListController.onPageLoadForInstance(cisId).url
      }
    }

    "must load this client's list for a POST when the saved list is missing" in {
      val application =
        applicationBuilder(
          userAnswers = Some(userAnswersWithMatchingCisId)
        ).build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmit(cisId, mode).url
          ).withFormUrlEncodedBody(
            "gotoPage"   -> "2",
            "searchTerm" -> "Alan"
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.GetSubcontractorListController.onPageLoadForInstance(cisId).url
      }
    }

    "must load this client's list when the saved list belongs to another client" in {
      val otherInstanceId = "other-cis-id"
      val userAnswers     = emptyUserAnswers
        .set(CisIdPage, otherInstanceId)
        .success
        .value
        .set(SubcontractorListPage, listResponse)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoad(cisId, mode).url
          )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.GetSubcontractorListController.onPageLoadForInstance(cisId).url
      }
    }

    "must redirect to no subcontractors exist when the stored list is empty" in {
      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value
          .set(SubcontractorListPage, GetSubcontractorListResponse(Seq.empty))
          .success
          .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoad(cisId, mode).url
          )

        val result =
          route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.NoSubcontractorsExistController.onPageLoad().url
      }
    }

    "must throw an IllegalStateException when subbieResourceRef is missing" in {
      val response =
        GetSubcontractorListResponse(
          subcontractors = Seq(
            subcontractors.head.copy(
              subbieResourceRef = None
            )
          )
        )

      val userAnswers =
        emptyUserAnswers
          .set(CisIdPage, cisId)
          .success
          .value
          .set(SubcontractorListPage, response)
          .success
          .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoad(cisId, mode).url
          )

        val result =
          route(application, request).value

        val exception =
          intercept[IllegalStateException] {
            status(result)
          }

        exception.getMessage mustEqual
          "Missing subbieResourceRef for subcontractorId 1"
      }
    }

    "date added" - {
      val dateUnsortedSubcontractors = Seq(
        GetSubcontractor(
          subcontractorId = 1L,
          utr = Some("1234567890"),
          pageVisited = None,
          partnerUtr = None,
          crn = None,
          firstName = Some("Alan"),
          nino = None,
          secondName = None,
          surname = Some("Smith"),
          partnershipTradingName = None,
          tradingName = None,
          subcontractorType = Some("soleTrader"),
          addressLine1 = None,
          addressLine2 = None,
          addressLine3 = None,
          addressLine4 = None,
          country = None,
          postcode = None,
          emailAddress = None,
          phoneNumber = None,
          mobilePhoneNumber = None,
          worksReferenceNumber = None,
          createDate = Some(LocalDateTime.of(2026, 4, 6, 10, 0)),
          lastUpdate = None,
          subbieResourceRef = Some(10L),
          matched = None,
          autoVerified = None,
          verified = Some("N"),
          verificationNumber = None,
          taxTreatment = Some("Unknown"),
          verificationDate = None,
          version = None,
          updatedTaxTreatment = None,
          lastMonthlyReturnDate = None,
          pendingVerifications = None
        ),
        GetSubcontractor(
          subcontractorId = 2L,
          utr = Some("2224567890"),
          pageVisited = None,
          partnerUtr = None,
          crn = None,
          firstName = Some("Peter"),
          nino = None,
          secondName = None,
          surname = Some("John"),
          partnershipTradingName = None,
          tradingName = None,
          subcontractorType = Some("soleTrader"),
          addressLine1 = None,
          addressLine2 = None,
          addressLine3 = None,
          addressLine4 = None,
          country = None,
          postcode = None,
          emailAddress = None,
          phoneNumber = None,
          mobilePhoneNumber = None,
          worksReferenceNumber = None,
          createDate = Some(LocalDateTime.of(2026, 9, 6, 10, 0)),
          lastUpdate = None,
          subbieResourceRef = Some(20L),
          matched = None,
          autoVerified = None,
          verified = Some("N"),
          verificationNumber = None,
          taxTreatment = Some("Unknown"),
          verificationDate = None,
          version = None,
          updatedTaxTreatment = None,
          lastMonthlyReturnDate = None,
          pendingVerifications = None
        ),
        GetSubcontractor(
          subcontractorId = 3L,
          utr = Some("9876543210"),
          pageVisited = None,
          partnerUtr = None,
          crn = None,
          firstName = Some("Brian"),
          nino = None,
          secondName = None,
          surname = Some("Jones"),
          partnershipTradingName = None,
          tradingName = None,
          subcontractorType = Some("soleTrader"),
          addressLine1 = None,
          addressLine2 = None,
          addressLine3 = None,
          addressLine4 = None,
          country = None,
          postcode = None,
          emailAddress = None,
          phoneNumber = None,
          mobilePhoneNumber = None,
          worksReferenceNumber = None,
          createDate = Some(LocalDateTime.of(2026, 5, 6, 10, 0)),
          lastUpdate = None,
          subbieResourceRef = Some(30L),
          matched = None,
          autoVerified = None,
          verified = Some("N"),
          verificationNumber = None,
          taxTreatment = Some("Unknown"),
          verificationDate = None,
          version = None,
          updatedTaxTreatment = None,
          lastMonthlyReturnDate = None,
          pendingVerifications = None
        )
      )

      val listResponse = GetSubcontractorListResponse(
        subcontractors = dateUnsortedSubcontractors
      )

      def userAnswersWithDateUnsortedSubcontractors: UserAnswers =
        emptyUserAnswers
          .set(CisIdPage, "900001")
          .success
          .value
          .set(SubcontractorListPage, listResponse)
          .success
          .value

      "must sort the subcontractorsList correctly in ascending order when some dateAdded has September" in {

        val formProvider       = new SubcontractorsListFormProvider()
        val form: Form[String] = formProvider().fill("")

        val rows: Seq[SubcontractorsListRow] = Seq(
          SubcontractorsListRow(
            id = "1L",
            name = "Smith, Alan",
            utr = "1234567890",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 Apr 2026",
            subbieResourceRef = 10L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/10/standard"
          ),
          SubcontractorsListRow(
            id = "3L",
            name = "Jones, Brian",
            utr = "9876543210",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 May 2026",
            subbieResourceRef = 30L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/30/standard"
          ),
          SubcontractorsListRow(
            id = "2L",
            name = "John, Peter",
            utr = "2224567890",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 Sep 2026",
            subbieResourceRef = 20L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/20/standard"
          )
        )

        val application = applicationBuilder(userAnswers = Some(userAnswersWithDateUnsortedSubcontractors))
          .build()

        running(application) {
          val instanceId = "900001"

          val url =
            routes.SubcontractorsListController
              .onPageLoad(instanceId, mode)
              .url

          val request = FakeRequest(GET, s"$url?sortBy=dateAdded&sortOrder=ascending")

          val result = route(application, request).value

          val view = application.injector.instanceOf[SubcontractorsListView]

          val paginationViewModel = PaginationViewModel(items = Seq.empty)

          status(result) mustBe OK
          contentAsString(result) mustEqual
            view(
              form,
              NormalMode,
              rows,
              paginationViewModel,
              1,
              1,
              0,
              3,
              instanceId,
              "",
              "all",
              "all",
              "dateAdded",
              "ascending",
              false
            )(request, messages(application)).toString
        }
      }

      "must must sort the subcontractorsList correctly in descending order when dateAdded has September" in {

        val formProvider       = new SubcontractorsListFormProvider()
        val form: Form[String] = formProvider().fill("")

        val rows: Seq[SubcontractorsListRow] = Seq(
          SubcontractorsListRow(
            id = "2L",
            name = "John, Peter",
            utr = "2224567890",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 Sep 2026",
            subbieResourceRef = 20L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/20/standard"
          ),
          SubcontractorsListRow(
            id = "3L",
            name = "Jones, Brian",
            utr = "9876543210",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 May 2026",
            subbieResourceRef = 30L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/30/standard"
          ),
          SubcontractorsListRow(
            id = "1L",
            name = "Smith, Alan",
            utr = "1234567890",
            verified = false,
            verificationNumber = "",
            taxTreatment = TaxTreatment.Unknown,
            dateAdded = "6 Apr 2026",
            subbieResourceRef = 10L,
            amendUrl = "http://localhost:6998/construction-industry-scheme/subcontractor/amend/start/10/standard"
          )
        )

        val application = applicationBuilder(userAnswers = Some(userAnswersWithDateUnsortedSubcontractors))
          .build()

        running(application) {

          val instanceId = "900001"

          val url =
            routes.SubcontractorsListController
              .onPageLoad(instanceId, mode)
              .url

          val request = FakeRequest(GET, s"$url?sortBy=dateAdded&sortOrder=descending")

          val result = route(application, request).value

          val view = application.injector.instanceOf[SubcontractorsListView]

          val paginationViewModel = PaginationViewModel(items = Seq.empty)

          status(result) mustBe OK
          contentAsString(result) mustEqual
            view(
              form,
              NormalMode,
              rows,
              paginationViewModel,
              1,
              1,
              0,
              3,
              instanceId,
              "",
              "all",
              "all",
              "dateAdded",
              "descending",
              false
            )(request, messages(application)).toString
        }
      }
    }

    "scoped subcontractor list" - {

      val otherInstanceId = "other-cis-id"

      val scopedResponse = GetSubcontractorListResponse(subcontractors)

      val otherResponse = GetSubcontractorListResponse(
        Seq(
          subcontractors.head.copy(
            subcontractorId = 3L,
            firstName = Some("David"),
            surname = Some("Brown"),
            subbieResourceRef = Some(30L)
          )
        )
      )

      def userAnswersWithOtherContractor: UserAnswers =
        emptyUserAnswers
          .set(CisIdPage, otherInstanceId)
          .success
          .value
          .set(SubcontractorListPage, otherResponse)
          .success
          .value
          .set(SubcontractorListPage(otherInstanceId), otherResponse)
          .success
          .value

      def userAnswersWithScopedSubcontractors: UserAnswers =
        userAnswersWithOtherContractor
          .set(SubcontractorListPage(cisId), scopedResponse)
          .success
          .value

      "must display only the subcontractors belonging to the supplied instanceId and preserve their scoped amendment links" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithScopedSubcontractors),
          isAgent = true
        ).build()

        running(application) {
          val config = application.injector.instanceOf[FrontendAppConfig]

          val requestA = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url
          )

          val requestB = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(otherInstanceId, mode).url
          )

          val amendUrlA1 =
            s"${config.cisTypeOfSubcontractorUrl}/amend/multi-tab/start/10/standard?cisId=$cisId"

          val amendUrlA2 =
            s"${config.cisTypeOfSubcontractorUrl}/amend/multi-tab/start/20/standard?cisId=$cisId"

          val amendUrlB =
            s"${config.cisTypeOfSubcontractorUrl}/amend/multi-tab/start/30/standard?cisId=$otherInstanceId"

          val resultA = route(application, requestA).value

          status(resultA) mustBe OK

          val docA  = Jsoup.parse(contentAsString(resultA))
          val rowsA = docA.select("tbody").text()

          rowsA must include("Smith, Alan")
          rowsA must include("Jones, Brian")
          rowsA must not include "Brown, David"

          docA.select(s"tbody a[href='$amendUrlA1']").size() mustBe 1
          docA.select(s"tbody a[href='$amendUrlA2']").size() mustBe 1
          docA.select(s"tbody a[href='$amendUrlB']").size() mustBe 0
          docA.select("tbody a[href*='/amend/start/']").size() mustBe 0

          val resultB = route(application, requestB).value

          status(resultB) mustBe OK

          val docB  = Jsoup.parse(contentAsString(resultB))
          val rowsB = docB.select("tbody").text()

          rowsB must include("Brown, David")
          rowsB must not include "Smith, Alan"
          rowsB must not include "Jones, Brian"

          docB.select(s"tbody a[href='$amendUrlB']").size() mustBe 1
          docB.select(s"tbody a[href='$amendUrlA1']").size() mustBe 0
          docB.select(s"tbody a[href='$amendUrlA2']").size() mustBe 0
          docB.select("tbody a[href*='/amend/start/']").size() mustBe 0

          val refreshedResultA = route(application, requestA).value

          status(refreshedResultA) mustBe OK

          val refreshedDocA  = Jsoup.parse(contentAsString(refreshedResultA))
          val refreshedRowsA = refreshedDocA.select("tbody").text()

          refreshedRowsA mustEqual rowsA

          refreshedDocA.select(s"tbody a[href='$amendUrlA1']").size() mustBe 1
          refreshedDocA.select(s"tbody a[href='$amendUrlA2']").size() mustBe 1
          refreshedDocA.select(s"tbody a[href='$amendUrlB']").size() mustBe 0
          refreshedDocA.select("tbody a[href*='/amend/start/']").size() mustBe 0
        }
      }

      "must display the scoped list when the shared CisIdPage is missing" in {
        val userAnswers = emptyUserAnswers
          .set(SubcontractorListPage(cisId), scopedResponse)
          .success
          .value

        val application = applicationBuilder(
          userAnswers = Some(userAnswers),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url
          )

          val result = route(application, request).value

          status(result) mustBe OK

          val rows = Jsoup.parse(contentAsString(result)).select("tbody").text()

          rows must include("Smith, Alan")
          rows must include("Jones, Brian")
        }
      }

      "must apply search and filters only to the scoped subcontractors list" in {
        val response = GetSubcontractorListResponse(
          Seq(
            subcontractors.head.copy(verified = Some("N"), taxTreatment = None),
            subcontractors(1).copy(verified = Some("N"), taxTreatment = None),
            subcontractors(1).copy(
              subcontractorId = 4L,
              surname = Some("Taylor"),
              subbieResourceRef = Some(40L),
              verified = Some("N"),
              taxTreatment = Some("Gross")
            )
          )
        )

        val userAnswers = userAnswersWithOtherContractor
          .set(SubcontractorListPage(cisId), response)
          .success
          .value

        val application = applicationBuilder(
          userAnswers = Some(userAnswers),
          isAgent = true
        ).build()

        running(application) {
          val url = routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url

          val request = FakeRequest(
            GET,
            s"$url?searchTerm=Brian&verificationStatus=notVerified&taxTreatment=unknown"
          )

          val result = route(application, request).value

          status(result) mustBe OK

          val rows = Jsoup.parse(contentAsString(result)).select("tbody").text()

          rows must include("Jones, Brian")
          rows must not include "Smith, Alan"
          rows must not include "Brown, David"
          rows must not include "Taylor, Brian"
        }
      }

      "must sort the scoped subcontractors by date added" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithScopedSubcontractors),
          isAgent = true
        ).build()

        running(application) {
          val url = routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url

          val request = FakeRequest(GET, s"$url?sortBy=dateAdded&sortOrder=ascending")

          val result = route(application, request).value

          status(result) mustBe OK

          val rows = Jsoup.parse(contentAsString(result)).select("tbody tr")

          rows.size() mustBe 2
          rows.get(0).text() must include("Smith, Alan")
          rows.get(1).text() must include("Jones, Brian")
        }
      }

      "must display the requested page of the scoped subcontractors list" in {
        val response = GetSubcontractorListResponse(
          (1 to 10).map { index =>
            subcontractors.head.copy(
              subcontractorId = index.toLong,
              firstName = Some(f"Worker $index%02d"),
              surname = Some("Smith"),
              subbieResourceRef = Some(index.toLong)
            )
          }
        )

        val userAnswers = userAnswersWithOtherContractor
          .set(SubcontractorListPage(cisId), response)
          .success
          .value

        val application = applicationBuilder(
          userAnswers = Some(userAnswers),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode, 2).url
          )

          val result = route(application, request).value

          status(result) mustBe OK

          val rows = Jsoup.parse(contentAsString(result)).select("tbody tr")

          rows.size() mustBe 2
          rows.get(0).text() must include("Smith, Worker 09")
          rows.get(1).text() must include("Smith, Worker 10")
        }
      }

      "must redirect to the scoped selected page with filters preserved when pagination is submitted" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithScopedSubcontractors),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url
          ).withFormUrlEncodedBody(
            "gotoPage"           -> "2",
            "searchTerm"         -> "Alan",
            "verificationStatus" -> "verified",
            "taxTreatment"       -> "gross",
            "sortBy"             -> "dateAdded",
            "sortOrder"          -> "descending"
          )

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          val redirectUrl       = redirectLocation(result).value
          val redirectedRequest = FakeRequest(GET, redirectUrl)

          redirectUrl.takeWhile(_ != '?') mustEqual
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url.takeWhile(_ != '?')

          redirectedRequest.getQueryString("page") mustBe Some("2")
          redirectedRequest.getQueryString("searchTerm") mustBe Some("Alan")
          redirectedRequest.getQueryString("verificationStatus") mustBe Some("verified")
          redirectedRequest.getQueryString("taxTreatment") mustBe Some("gross")
          redirectedRequest.getQueryString("sortBy") mustBe Some("dateAdded")
          redirectedRequest.getQueryString("sortOrder") mustBe Some("descending")
        }
      }

      "must redirect to scoped page 1 when gotoPage is not submitted" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithScopedSubcontractors),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url
          ).withFormUrlEncodedBody("searchTerm" -> "Brian")

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          val redirectUrl       = redirectLocation(result).value
          val redirectedRequest = FakeRequest(GET, redirectUrl)

          redirectUrl.takeWhile(_ != '?') mustEqual
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url.takeWhile(_ != '?')

          redirectedRequest.getQueryString("page").getOrElse("1") mustBe "1"
          redirectedRequest.getQueryString("searchTerm") mustBe Some("Brian")
        }
      }

      "must return BadRequest and display the scoped list when the search form is invalid" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithScopedSubcontractors),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url
          ).withFormUrlEncodedBody("searchTerm" -> ("a" * (forms.Validation.subcontractorSearchMaxLength + 1)))

          val result = route(application, request).value

          status(result) mustBe BAD_REQUEST

          val doc  = Jsoup.parse(contentAsString(result))
          val rows = doc.select("tbody").text()

          doc.select(".govuk-error-summary").size() mustBe 1
          rows must include("Smith, Alan")
          rows must include("Jones, Brian")
          rows must not include "Brown, David"

          val submitUrl = routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url

          doc.select(s"form[action='$submitUrl']").size() mustBe 1
        }
      }

      "must redirect to Journey Recovery for a scoped GET when only another contractor's list exists" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithOtherContractor),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url
          )

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery for a scoped POST when only another contractor's list exists" in {
        val application = applicationBuilder(
          userAnswers = Some(userAnswersWithOtherContractor),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url
          ).withFormUrlEncodedBody("searchTerm" -> "David")

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to scoped no subcontractors exist when the scoped list is empty" in {
        val userAnswers = userAnswersWithOtherContractor
          .set(SubcontractorListPage(cisId), GetSubcontractorListResponse(Seq.empty))
          .success
          .value

        val application = applicationBuilder(
          userAnswers = Some(userAnswers),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            GET,
            routes.SubcontractorsListController.onPageLoadForInstance(cisId, mode).url
          )

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            routes.NoSubcontractorsExistController.onPageLoadForInstance(cisId).url
        }
      }

      "must redirect to scoped no subcontractors exist for a POST when the scoped list is empty" in {
        val userAnswers = userAnswersWithOtherContractor
          .set(SubcontractorListPage(cisId), GetSubcontractorListResponse(Seq.empty))
          .success
          .value

        val application = applicationBuilder(
          userAnswers = Some(userAnswers),
          isAgent = true
        ).build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.SubcontractorsListController.onSubmitForInstance(cisId, mode).url
          ).withFormUrlEncodedBody("searchTerm" -> "Alan")

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            routes.NoSubcontractorsExistController.onPageLoadForInstance(cisId).url
        }
      }
    }
  }
}
