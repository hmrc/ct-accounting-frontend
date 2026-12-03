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
import controllers.actions.*
import helpers.payments.PaymentsOnAccountResponseHelper
import models.agentValidation.HasClient
import models.UserAnswers
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.manageClient.UtrQuery
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.agentValidation.HasClientService
import services.payments.PaymentsOnAccountService
import uk.gov.hmrc.http.HeaderCarrier
import viewmodels.payments.PaymentsOnAccountViewModel
import views.html.payments.PaymentsOnAccountView
import play.api.i18n.{Messages, MessagesApi}

import scala.concurrent.{ExecutionContext, Future}

class PaymentsOnAccountControllerSpec extends SpecBase with MockitoSugar with PaymentsOnAccountResponseHelper {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private val application             = applicationBuilder().build()
  private val messagesApi             = application.injector.instanceOf[MessagesApi]
  private val cc                      = application.injector.instanceOf[MessagesControllerComponents]
  private val view                    = application.injector.instanceOf[PaymentsOnAccountView]
  private implicit val msgs: Messages = messages(application)
  private val utr                     = "1234567890"

  private val withUtr    = UserAnswers("test-user-id").set(UtrQuery, utr).success.value
  private val invalidUtr = UserAnswers("test-user-id").set(UtrQuery, "not-a-number").success.value
  private val noUtr      = UserAnswers("test-user-id")

  private val clientFound: Future[HasClient]    = Future.successful(HasClient(status = true))
  private val clientNotFound: Future[HasClient] = Future.successful(HasClient(status = false))

  private val journeyRecoveryUrl = controllers.routes.JourneyRecoveryController.onPageLoad().url
  private val unauthorisedUrl    = controllers.routes.UnauthorisedController.onPageLoad().url

  private def serviceReturning(result: Future[?]): PaymentsOnAccountService = {
    val service = mock[PaymentsOnAccountService]
    when(service.getPaymentsOnAccount(any())(any[HeaderCarrier]))
      .thenReturn(result.asInstanceOf[Future[models.payments.PaymentsOnAccountResponse]]) // adjust package
    service
  }

  private def controllerFor(
    isAgent: Boolean,
    answers: Option[UserAnswers],
    service: PaymentsOnAccountService,
    hasClient: Future[HasClient] = clientFound
  ) = {
    val repo = mock[SessionRepository]
    when(repo.get(any[String]())).thenReturn(Future.successful(answers))

    val hasClientService = mock[HasClientService]
    when(hasClientService.getHasClient(any())(any())).thenReturn(hasClient)

    new PaymentsOnAccountController(
      messagesApi,
      new CTActions(
        new StubIdentifierAction(
          irAgentReference = if (isAgent) Some("ABC123") else None,
          isAgentUser = isAgent
        ),
        new DataRetrievalActionImpl(repo),
        new DataRequiredActionImpl(),
        new AgentClientOrgAuthorisationGuard(new AgentClientAuthorisationGuard(hasClientService))
      ),
      cc,
      view,
      service
    )
  }

  "PaymentsOnAccountController" - {

    "must return OK with the correct view showing a single record" in {
      val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))
      val request = FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url)

      val result = controllerFor(true, Some(withUtr), service).onPageLoad(Some(1))(request)

      val viewModel = PaymentsOnAccountViewModel.toViewModel(
        paymentsOnAccountSingleList,
        Some(1),
        pageUrl = pageNumber => routes.PaymentsOnAccountController.onPageLoad(Some(pageNumber)).url
      )

      status(result) mustEqual OK
      contentAsString(result) mustEqual view(viewModel)(request, messages(application)).toString
      verify(service, times(1)).getPaymentsOnAccount(org.mockito.ArgumentMatchers.eq(1234567890L))(any[HeaderCarrier])
    }

    "must return OK when no page number is supplied" in {
      val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

      val result = controllerFor(true, Some(withUtr), service)
        .onPageLoad(None)(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(None).url))

      status(result) mustEqual OK
    }

    "must redirect to journey recovery when the service fails" in {
      val service = serviceReturning(Future.failed(new RuntimeException("Error")))

      val result = controllerFor(true, Some(withUtr), service)
        .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
    }

    "must redirect to journey recovery and not call the service when the UTR is not numeric" in {
      val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

      val result = controllerFor(true, Some(invalidUtr), service)
        .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
      verify(service, never()).getPaymentsOnAccount(any())(any[HeaderCarrier])
    }

    "must redirect to journey recovery when there is no session" in {
      val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

      val result = controllerFor(true, None, service)
        .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual journeyRecoveryUrl
      verify(service, never()).getPaymentsOnAccount(any())(any[HeaderCarrier])
    }

    "client authorisation guard" - {

      "must redirect an agent to unauthorised and not call the service when the UTR is not associated with the client" in {
        val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

        val result = controllerFor(true, Some(withUtr), service, clientNotFound)
          .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual unauthorisedUrl
        verify(service, never()).getPaymentsOnAccount(any())(any[HeaderCarrier])
      }

      "must redirect an agent to unauthorised when there is no UTR in the session" in {
        val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

        val result = controllerFor(true, Some(noUtr), service)
          .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual unauthorisedUrl
      }

      "must redirect an agent to journey recovery when the has-client call fails" in {
        val service = serviceReturning(Future.successful(paymentsOnAccountSingleList))

        val result = controllerFor(true, Some(withUtr), service, Future.failed(new RuntimeException("upstream")))
          .onPageLoad(Some(1))(FakeRequest(GET, routes.PaymentsOnAccountController.onPageLoad(Some(1)).url))

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl
      }
    }
  }
}
