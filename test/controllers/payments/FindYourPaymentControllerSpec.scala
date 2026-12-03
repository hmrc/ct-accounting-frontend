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

import base.{CTActionsSpec, SpecBase}
import forms.payments.FindYourPaymentFormProvider
import models.UserAnswers
import models.agentValidation.HasClient
import models.payments.PaymentSearchCriteria
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import pages.payments.PaymentSearchCriteriaPage
import play.api.inject.bind
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.payments.FindYourPaymentView

import java.time.LocalDate
import scala.concurrent.{ExecutionContext, Future}

class FindYourPaymentControllerSpec extends SpecBase with CTActionsSpec {

  implicit val ec: ExecutionContext = ExecutionContext.global

  // Route-based application: used for content and form tests
  private def build(
    answers: Option[UserAnswers] = Some(withUtr),
    repo: SessionRepository = mock[SessionRepository]
  ) = {
    when(repo.set(any[UserAnswers]())).thenReturn(Future.successful(true))

    applicationBuilder(answers)
      .overrides(bind[SessionRepository].toInstance(repo))
      .build()
  }

  // Agent-based controller: used for guard tests so the real guard runs
  private def agentController(
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound,
    repo: SessionRepository = mock[SessionRepository]
  ) = {
    when(repo.set(any[UserAnswers]())).thenReturn(Future.successful(true))

    val app = applicationBuilder().build()
    new FindYourPaymentController(
      app.injector.instanceOf[MessagesControllerComponents],
      ctActionsFor(isAgent = true, answers, hasClient),
      repo,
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
        val request = FakeRequest(GET, routes.FindYourPaymentController.onPageLoad().url)
        val result  = route(application, request).value
        val page    = contentAsString(result)

        status(result) mustEqual OK
        page must include("Find your payment")
      }
    }

    "must display the amount field and its hint for a GET" in {
      val application = build()

      running(application) {
        val request = FakeRequest(GET, routes.FindYourPaymentController.onPageLoad().url)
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
        val result = route(application, FakeRequest(GET, routes.FindYourPaymentController.onPageLoad().url)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl
      }
    }

    "must redirect to unauthorised on a GET when the UTR is not associated with the client" in {
      val result = agentController(hasClient = clientNotFound).onPageLoad(FakeRequest(GET, "/find-your-payment"))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
    }

    "must redirect to unauthorised on a GET when there is no UTR in the session" in {
      val result = agentController(Some(noUtr)).onPageLoad(FakeRequest(GET, "/find-your-payment"))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
    }

    "must redirect to journey recovery on a GET when the has-client call fails" in {
      val result = agentController(hasClient = Future.failed(new RuntimeException("upstream")))
        .onPageLoad(FakeRequest(GET, "/find-your-payment"))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }

    "must save the criteria and redirect to the payment results page when the submitted form is valid" in {
      val repo        = mock[SessionRepository]
      val application = build(repo = repo)

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("1570.67")*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.PaymentResultsController.onPageLoad().url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(repo, times(1)).set(captor.capture())
        captor.getValue.get(PaymentSearchCriteriaPage).value mustEqual
          PaymentSearchCriteria(BigDecimal("1570.67"), None, None)
      }
    }

    "must save the dates when they are supplied" in {
      val repo        = mock[SessionRepository]
      val application = build(repo = repo)

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("1570.67", ("1", "1", "2024"), ("1", "1", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(repo).set(captor.capture())
        captor.getValue.get(PaymentSearchCriteriaPage).value mustEqual
          PaymentSearchCriteria(
            BigDecimal("1570.67"),
            Some(LocalDate.of(2024, 1, 1)),
            Some(LocalDate.of(2025, 1, 1))
          )
      }
    }

    "must return BAD_REQUEST, display an error and not save when the submitted form is invalid" in {
      val repo        = mock[SessionRepository]
      val application = build(repo = repo)

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("")*)

        val result = route(application, request).value
        val page   = contentAsString(result)

        status(result) mustEqual BAD_REQUEST
        page must include("Enter your payment amount in the correct format, like 1570.67 or 1500.00")
        verify(repo, never()).set(any[UserAnswers]())
      }
    }

    "must reject an end date earlier than the start date and not save" in {
      val repo        = mock[SessionRepository]
      val application = build(repo = repo)

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("1570.67", ("31", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value
        val page   = contentAsString(result)

        status(result) mustEqual BAD_REQUEST
        page must include("Enter an End date that is later than the Start date")
        page must include("The start date must be before the end date")
        page must include("The end date must be after the start date")
        verify(repo, never()).set(any[UserAnswers]())
      }
    }

    "must reject an end date equal to the start date" in {
      val application = build()

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("1570.67", ("1", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) must include("Enter an End date that is later than the Start date")
      }
    }

    "must show the date-range error when the amount is empty" in {
      val application = build()

      running(application) {
        val request = FakeRequest(POST, routes.FindYourPaymentController.onSubmit().url)
          .withFormUrlEncodedBody(formData("", ("31", "3", "2025"), ("1", "3", "2025"))*)

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) must include("Enter an End date that is later than the Start date")
      }
    }

    "must redirect to unauthorised and not save on a POST when the guard rejects the request" in {
      val repo    = mock[SessionRepository]
      val request = FakeRequest(POST, "/find-your-payment").withFormUrlEncodedBody(formData("1570.67")*)

      val result = agentController(hasClient = clientNotFound, repo = repo).onSubmit(request)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(repo, never()).set(any[UserAnswers]())
    }

    "must redirect to unauthorised and not save on a POST when there is no UTR in the session" in {
      val repo    = mock[SessionRepository]
      val request = FakeRequest(POST, "/find-your-payment").withFormUrlEncodedBody(formData("1570.67")*)

      val result = agentController(Some(noUtr), repo = repo).onSubmit(request)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(repo, never()).set(any[UserAnswers]())
    }
  }
}
