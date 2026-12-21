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
import helpers.payments.PaymentsOnAccountResponseHelper
import models.UserAnswers
import models.agentValidation.HasClient
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import play.api.i18n.MessagesApi
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.payments.PaymentsOnAccountService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.payments.PaymentsOnAccountView
import scala.concurrent.{ExecutionContext, Future}

class PaymentsOnAccountControllerSpec
    extends SpecBase
    with PaymentJourneySpecSupport
    with PaymentsOnAccountResponseHelper {
  implicit val ec: ExecutionContext           = ExecutionContext.global
  private val app                             = applicationBuilder().configure(paymentUrlConfig).build()
  private def controller(
    service: PaymentsOnAccountService,
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound
  ) = new PaymentsOnAccountController(
    app.injector.instanceOf[MessagesApi],
    ctActionsFor(true, answers, hasClient),
    app.injector.instanceOf[MessagesControllerComponents],
    app.injector.instanceOf[PaymentsOnAccountView],
    service
  )
  private def request(id: String = journeyId) =
    FakeRequest(GET, journeyUrl(routes.PaymentsOnAccountController.onPageLoad(Some(1)).url, id))
  private def serviceReturning()              = {
    val service = mock[PaymentsOnAccountService]
    when(service.getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]()))
      .thenReturn(Future.successful(paymentsOnAccountSingleList))
    service
  }
  "PaymentsOnAccountController" - {
    "render payments for the selected client and preserve the journey" in {
      val service = serviceReturning()
      val result  = controller(service).onPageLoad(Some(1))(request())
      status(result) mustEqual OK
      contentAsString(result) must include(s"journeyId=$journeyId")
      verify(service).getPaymentsOnAccount(eqTo(1234567890L))(any[HeaderCarrier]())
    }
    "use the client from the requested tab" in {
      val service = serviceReturning()
      val answers = withUtr.copy(journeys = withUtr.journeys + ("other-tab" -> clientJourney("9876543210")))
      val result  = controller(service, Some(answers)).onPageLoad(Some(1))(request("other-tab"))
      status(result) mustEqual OK
      verify(service).getPaymentsOnAccount(eqTo(9876543210L))(any[HeaderCarrier]())
    }
    "reject an unknown agent journey without calling the payment service" in {
      val service = serviceReturning()
      val result  = controller(service).onPageLoad(Some(1))(request("unknown"))
      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(service, never()).getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]())
    }
    "recover when the session is missing" in {
      val service = serviceReturning()
      val result  = controller(service, None).onPageLoad(Some(1))(request())
      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
      verify(service, never()).getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]())
    }
    "reject an unauthorised client" in {
      val service = serviceReturning()
      val result  = controller(service, hasClient = clientNotFound).onPageLoad(Some(1))(request())
      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual unauthorisedUrl
      verify(service, never()).getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]())
    }
    "recover when the payment service fails" in {
      val service = serviceReturning()
      when(service.getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]()))
        .thenReturn(Future.failed(new RuntimeException("upstream")))
      val result  = controller(service).onPageLoad(Some(1))(request())
      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }
    "recover when an organisation request has no journey ID" in {
      val service = serviceReturning()

      val orgController = new PaymentsOnAccountController(
        app.injector.instanceOf[MessagesApi],
        ctActionsFor(false, Some(withUtr), clientFound),
        app.injector.instanceOf[MessagesControllerComponents],
        app.injector.instanceOf[PaymentsOnAccountView],
        service
      )

      val request = FakeRequest(
        GET,
        routes.PaymentsOnAccountController.onPageLoad(Some(1)).url
      )

      val result = orgController.onPageLoad(Some(1))(request)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl

      verify(service, never())
        .getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]())
    }
    "preserve the journey ID in pagination links" in {
      val service = serviceReturning()

      when(service.getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]()))
        .thenReturn(Future.successful(paymentsOnAccountPaginatedList))

      val result = controller(service).onPageLoad(Some(1))(request())

      status(result) mustEqual OK

      val doc   = org.jsoup.Jsoup.parse(contentAsString(result))
      val links = doc.select(".govuk-pagination a[href]")

      links.isEmpty mustBe false

      val expectedUrl = journeyUrl(
        routes.PaymentsOnAccountController.onPageLoad(Some(2)).url,
        journeyId
      )

      links.select("a[href]").eachAttr("href").contains(expectedUrl) mustBe true

      (0 until links.size()).foreach { index =>
        links.get(index).attr("href") must include(
          s"journeyId=$journeyId"
        )
      }

      verify(service)
        .getPaymentsOnAccount(eqTo(1234567890L))(any[HeaderCarrier]())
    }
    "recover when the selected client has an invalid UTR" in {
      val service = serviceReturning()

      val answers = withUtr.copy(
        journeys = withUtr.journeys +
          (journeyId -> clientJourney("invalid-utr"))
      )

      val result = controller(
        service,
        Some(answers)
      ).onPageLoad(Some(1))(request())

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl

      verify(service, never())
        .getPaymentsOnAccount(any[Long]())(any[HeaderCarrier]())
    }
  }
}
