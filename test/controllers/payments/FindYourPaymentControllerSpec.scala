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

package controllers.payments

import base.SpecBase
import forms.payments.FindYourPaymentFormProvider
import models.UserAnswers
import models.agentValidation.HasClient
import models.payments.PaymentSearchCriteria
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import pages.payments.PaymentSearchCriteriaPage
import play.api.inject.bind
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.session.SessionManagementService
import models.session.JourneyAnswers
import play.api.libs.json.Writes
import org.mockito.ArgumentMatchers.eq as eqTo
import views.html.payments.FindYourPaymentView

import java.time.LocalDate
import scala.concurrent.{ExecutionContext, Future}

class FindYourPaymentControllerSpec extends SpecBase with PaymentJourneySpecSupport {

  implicit val ec: ExecutionContext = ExecutionContext.global

  // Route-based application: used for content and form tests
  private def build(
    answers: Option[UserAnswers] = Some(withUtr),
    sessionService: SessionManagementService = mock[SessionManagementService]
  ) = {
    when(
      sessionService.setJourneyAnswer[PaymentSearchCriteria](any[String](), any[String](), any(), any())(
        any[Writes[PaymentSearchCriteria]]()
      )
    ).thenReturn(Future.successful(Some(JourneyAnswers())))

    applicationBuilder(answers)
      .configure(paymentUrlConfig)
      .overrides(
        bind[SessionManagementService].toInstance(sessionService)
      )
      .build()
  }

  // Agent-based controller: used for guard tests so the real guard runs
  private def agentController(
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound,
    sessionService: SessionManagementService = mock[SessionManagementService]
  ) = {
    when(
      sessionService.setJourneyAnswer[PaymentSearchCriteria](any[String](), any[String](), any(), any())(
        any[Writes[PaymentSearchCriteria]]()
      )
    ).thenReturn(Future.successful(Some(JourneyAnswers())))

    val app = applicationBuilder().configure(paymentUrlConfig).build()
    new FindYourPaymentController(
      app.injector.instanceOf[MessagesControllerComponents],
      ctActionsFor(isAgent = true, answers, hasClient),
      sessionService,
      app.injector.instanceOf[FindYourPaymentView],
      app.injector.instanceOf[FindYourPaymentFormProvider]
    )
  }

  private def formData(
    amount: String,
    start: (String, String, String) = ("", "", ""),
    end: (String, String, String) = ("", "", "")
  )          = Seq(
    "amount"          -> amount,
    "startDate.day"   -> start._1,
    "startDate.month" -> start._2,
    "startDate.year"  -> start._3,
    "endDate.day"     -> end._1,
    "endDate.month"   -> end._2,
    "endDate.year"    -> end._3
  )

  "FindYourPayment Controller" - {

    "must return OK and display the find your payment page for a GET" in {
      val application = build()

      running(application) {
        val request = FakeRequest(GET, journeyUrl(routes.FindYourPaymentController.onPageLoad().url))
        val result  = route(application, request).value
        val page    = contentAsString(result)

        status(result) mustEqual OK
        page must include("Find your payment")
        page must include(s"http://localhost:11201/ct-management/?journeyId=$journeyId")
      }
    }

    "must display the amount field and its hint for a GET" in {
      val application = build()

      running(application) {
        val request = FakeRequest(GET, journeyUrl(routes.FindYourPaymentController.onPageLoad().url))
        val result  = route(application, request).value
        val page    = contentAsString(result)

        status(result) mustEqual OK
        page must include("Amount")
        page must include("Enter the exact amount, including pence. For example, 2020.67")
        page must include("include the pence value exactly as it appears")
        page must include("do not include the currency symbol")
        page must include("Start date (optional)")
        page must include("End date (optional)")
        page must include("Find payment")
      }
    }

    "must redirect to journey recovery on a GET when there is no session" in {
      val application = build(None)

      running(application) {
        val result =
          route(application, FakeRequest(GET, journeyUrl(routes.FindYourPaymentController.onPageLoad().url))).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl
      }
    }

    "must redirect to unauthorised on a GET when the UTR is not associated with the client" in {
      val result =
        agentController(hasClient = clientNotFound).onPageLoad(FakeRequest(GET, journeyUrl("/find-your-payment")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
    }

    "must redirect to unauthorised on a GET when there is no UTR in the session" in {
      val result = agentController(Some(noUtr)).onPageLoad(FakeRequest(GET, journeyUrl("/find-your-payment")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
    }

    "must redirect to journey recovery on a GET when the has-client call fails" in {
      val result = agentController(hasClient = Future.failed(new RuntimeException("upstream")))
        .onPageLoad(FakeRequest(GET, journeyUrl("/find-your-payment")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }

    "must save the criteria and redirect to the payment results page when the submitted form is valid" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("1570.67")*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyUrl(routes.PaymentResultsController.onPageLoad().url)

        verify(sessionService).setJourneyAnswer[PaymentSearchCriteria](
          eqTo("test-user-id"),
          eqTo(journeyId),
          eqTo(PaymentSearchCriteriaPage),
          eqTo(PaymentSearchCriteria(BigDecimal("1570.67"), None, None))
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }

    "must save the dates when they are supplied" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("1570.67", ("1", "1", "2024"), ("1", "1", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        verify(sessionService).setJourneyAnswer[PaymentSearchCriteria](
          eqTo("test-user-id"),
          eqTo(journeyId),
          eqTo(PaymentSearchCriteriaPage),
          eqTo(
            PaymentSearchCriteria(
              BigDecimal("1570.67"),
              Some(LocalDate.of(2024, 1, 1)),
              Some(LocalDate.of(2025, 1, 1))
            )
          )
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }

    "must return BAD_REQUEST, display an error and not save when the submitted form is invalid" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("")*)

        val result = route(application, request).value
        val page   = contentAsString(result)

        status(result) mustEqual BAD_REQUEST
        page must include("Enter your payment amount in the correct format, like 1570.67 or 1500.00")
        verify(sessionService, never()).setJourneyAnswer[PaymentSearchCriteria](
          any[String](),
          any[String](),
          any(),
          any()
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }

    "must reject an end date earlier than the start date and not save" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("1570.67", ("31", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value
        val page   = contentAsString(result)

        status(result) mustEqual BAD_REQUEST
        page must include("Enter an End date that is later than the Start date")
        page must include("The start date must be before the end date")
        page must include("The end date must be after the start date")
        verify(sessionService, never()).setJourneyAnswer[PaymentSearchCriteria](
          any[String](),
          any[String](),
          any(),
          any()
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }

    "must reject an end date equal to the start date" in {
      val application = build()

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("1570.67", ("1", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) must include("Enter an End date that is later than the Start date")
      }
    }

    "must show the date-range error when the amount is empty" in {
      val application = build()

      running(application) {
        val request = FakeRequest(POST, journeyUrl(routes.FindYourPaymentController.onSubmit().url))
          .withFormUrlEncodedBody(formData("", ("31", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) must include("Enter an End date that is later than the Start date")
      }
    }

    "must redirect to unauthorised and not save on a POST when the guard rejects the request" in {
      val sessionService = mock[SessionManagementService]
      val request        = FakeRequest(POST, journeyUrl("/find-your-payment")).withFormUrlEncodedBody(formData("1570.67")*)

      val result = agentController(hasClient = clientNotFound, sessionService = sessionService).onSubmit(request)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(sessionService, never()).setJourneyAnswer[PaymentSearchCriteria](
        any[String](),
        any[String](),
        any(),
        any()
      )(any[Writes[PaymentSearchCriteria]]())
    }

    "must redirect to unauthorised and not save on a POST when there is no UTR in the session" in {
      val sessionService = mock[SessionManagementService]
      val request        = FakeRequest(POST, journeyUrl("/find-your-payment")).withFormUrlEncodedBody(formData("1570.67")*)

      val result = agentController(Some(noUtr), sessionService = sessionService).onSubmit(request)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(sessionService, never()).setJourneyAnswer[PaymentSearchCriteria](
        any[String](),
        any[String](),
        any(),
        any()
      )(any[Writes[PaymentSearchCriteria]]())
    }
    "must redirect to journey recovery when saving the payment criteria returns None" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      when(
        sessionService.setJourneyAnswer[PaymentSearchCriteria](
          any[String](),
          any[String](),
          any(),
          any()
        )(any[Writes[PaymentSearchCriteria]]())
      ).thenReturn(Future.successful(None))

      running(application) {
        val request = FakeRequest(
          POST,
          journeyUrl(routes.FindYourPaymentController.onSubmit().url)
        ).withFormUrlEncodedBody(formData("1570.67")*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl

        verify(sessionService).setJourneyAnswer[PaymentSearchCriteria](
          eqTo("test-user-id"),
          eqTo(journeyId),
          eqTo(PaymentSearchCriteriaPage),
          eqTo(PaymentSearchCriteria(BigDecimal("1570.67"), None, None))
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }
    "must redirect to journey recovery and not save on a POST when the journey ID is missing" in {
      val sessionService = mock[SessionManagementService]
      val application    = build(sessionService = sessionService)

      running(application) {
        val request = FakeRequest(
          POST,
          routes.FindYourPaymentController.onSubmit().url
        ).withFormUrlEncodedBody(formData("1570.67")*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl

        verify(sessionService, never()).setJourneyAnswer[PaymentSearchCriteria](
          any[String](),
          any[String](),
          any(),
          any()
        )(any[Writes[PaymentSearchCriteria]]())
      }
    }
    "must redirect to journey recovery on a GET when the journey ID is missing" in {
      val application = build()

      running(application) {
        val request = FakeRequest(
          GET,
          routes.FindYourPaymentController.onPageLoad().url
        )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl
      }
    }
    "must prepopulate the form with saved payment search criteria" in {
      val criteria = PaymentSearchCriteria(
        BigDecimal("1570.67"),
        Some(LocalDate.of(2024, 1, 15)),
        Some(LocalDate.of(2025, 2, 20))
      )

      val journey = withUtr
        .journeys(journeyId)
        .set(PaymentSearchCriteriaPage, criteria)
        .get

      val answers = withUtr.copy(
        journeys = withUtr.journeys + (journeyId -> journey)
      )

      val application = build(Some(answers))

      running(application) {
        val request = FakeRequest(
          GET,
          journeyUrl(routes.FindYourPaymentController.onPageLoad().url)
        )

        val result = route(application, request).value

        status(result) mustEqual OK

        val doc = org.jsoup.Jsoup.parse(contentAsString(result))

        doc.select("input[name=amount]").`val`() mustEqual "1570.67"

        doc.select("input[name=startDate.day]").`val`() mustEqual "15"
        doc.select("input[name=startDate.month]").`val`() mustEqual "1"
        doc.select("input[name=startDate.year]").`val`() mustEqual "2024"

        doc.select("input[name=endDate.day]").`val`() mustEqual "20"
        doc.select("input[name=endDate.month]").`val`() mustEqual "2"
        doc.select("input[name=endDate.year]").`val`() mustEqual "2025"
      }
    }
  }
}
