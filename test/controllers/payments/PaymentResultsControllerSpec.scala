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
import helpers.payments.PaymentResultsHelper
import models.UserAnswers
import models.agentValidation.HasClient
import models.payments.PaymentSearchCriteria
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import pages.payments.PaymentSearchCriteriaPage
import play.api.i18n.MessagesApi
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*

import services.payments.PaymentResultsService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.payments.PaymentResultsView

import java.time.LocalDate
import scala.concurrent.{ExecutionContext, Future}

class PaymentResultsControllerSpec extends SpecBase with PaymentJourneySpecSupport with PaymentResultsHelper {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private val application = applicationBuilder().configure(paymentUrlConfig).build()
  private val messagesApi = application.injector.instanceOf[MessagesApi]
  private val cc          = application.injector.instanceOf[MessagesControllerComponents]
  private val view        = application.injector.instanceOf[PaymentResultsView]

  private val taxRef = 1111444444L

  private val criteria = PaymentSearchCriteria(
    BigDecimal(38000),
    Some(LocalDate.of(2006, 1, 1)),
    Some(LocalDate.of(2008, 1, 1))
  )

  private val utrAnswers   = UserAnswers("test-user-id", journeys = Map(journeyId -> clientJourney(taxRef.toString)))
  private val withCriteria = utrAnswers.copy(journeys =
    Map(journeyId -> clientJourney(taxRef.toString).set(PaymentSearchCriteriaPage, criteria).success.value)
  )

  private def serviceReturning(result: Future[?]): PaymentResultsService = {
    val service = mock[PaymentResultsService]
    when(service.getPaymentSearchResult(any(), any(), any(), any())(any[HeaderCarrier]))
      .thenReturn(result.asInstanceOf[Future[models.payments.PaymentSearchResultResponse]]) // adjust package
    service
  }

  private def controllerFor(
    service: PaymentResultsService,
    answers: Option[UserAnswers] = Some(withCriteria),
    hasClient: Future[HasClient] = clientFound
  ) =
    new PaymentResultsController(messagesApi, ctActionsFor(true, answers, hasClient), cc, service, view)

  private def neverCalled(service: PaymentResultsService) =
    verify(service, never()).getPaymentSearchResult(any(), any(), any(), any())(any[HeaderCarrier])

  "PaymentResultsController" - {

    "use only the selected journey when another tab has different criteria" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))
      val other   =
        clientJourney("9876543210").set(PaymentSearchCriteriaPage, criteria.copy(amount = BigDecimal(99))).success.value
      val answers = withCriteria.copy(journeys = withCriteria.journeys + ("other-tab" -> other))
      val result  = controllerFor(service, Some(answers)).onPageLoad(None)(
        FakeRequest(GET, journeyUrl(routes.PaymentResultsController.onPageLoad(None).url))
      )
      status(result) mustEqual OK
      verify(service).getPaymentSearchResult(
        eqTo(taxRef),
        eqTo(criteria.amount),
        eqTo(criteria.fromDate),
        eqTo(criteria.toDate)
      )(any[HeaderCarrier])
    }

    "return 200 and a successful response for payment results" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))
      val request = FakeRequest(GET, journeyUrl(routes.PaymentResultsController.onPageLoad(None).url))

      val result = controllerFor(service).onPageLoad(None)(request)

      status(result) mustEqual OK
      contentAsString(result) must include(s"journeyId=$journeyId")
    }

    "return 200 and a successful response for payment results when page number given" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))
      val request = FakeRequest(GET, journeyUrl(routes.PaymentResultsController.onPageLoad(Some(2)).url))

      val result = controllerFor(service).onPageLoad(Some(2))(request)

      status(result) mustEqual OK
      request.getQueryString("page") mustEqual Some("2")
      request.getQueryString("journeyId") mustEqual Some(journeyId)
      contentAsString(result) must include(s"journeyId=$journeyId")
    }

    "call the service with the UTR and the search criteria saved in the session" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result = controllerFor(service).onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual OK
      verify(service, times(1)).getPaymentSearchResult(
        eqTo(taxRef),
        eqTo(BigDecimal(38000)),
        eqTo(criteria.fromDate),
        eqTo(criteria.toDate)
      )(any[HeaderCarrier])
    }

    "return 303 and redirect to Journey recovery when the service fails" in {
      val service = serviceReturning(Future.failed(new RuntimeException("error")))

      val result = controllerFor(service).onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }

    "return 303 to Journey recovery and not call the service when no search criteria are in the session" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result =
        controllerFor(service, Some(utrAnswers)).onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
      neverCalled(service)
    }

    "return 303 to Journey recovery and not call the service when there is no session" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result = controllerFor(service, None).onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
      neverCalled(service)
    }

    "return 303 to unauthorised and not call the service when the UTR is not associated with the client" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result =
        controllerFor(service, hasClient = clientNotFound).onPageLoad(None)(
          FakeRequest(GET, journeyUrl("/payment-results"))
        )

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      neverCalled(service)
    }

    "return 303 to unauthorised when there is no UTR in the session" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result =
        controllerFor(service, Some(noUtr)).onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
    }

    "return 303 to Journey recovery when the has-client call fails" in {
      val service = serviceReturning(Future.successful(multiplePaymentSearchResult))

      val result = controllerFor(service, hasClient = Future.failed(new RuntimeException("upstream")))
        .onPageLoad(None)(FakeRequest(GET, journeyUrl("/payment-results")))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }
  }
}
