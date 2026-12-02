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

package controllers.actions

import base.SpecBase
import models.UserAnswers
import models.agentValidation.HasClient
import models.requests.DataRequest
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.manageClient.UtrQuery
import play.api.test.FakeRequest
import services.agentValidation.HasClientService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class AgentClientAuthorisationGuardSpec extends SpecBase with MockitoSugar {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private val withUtr    = UserAnswers("test-user-id").set(UtrQuery, "1234567890").success.value
  private val withoutUtr = UserAnswers("test-user-id")

  private def request(answers: UserAnswers) =
    DataRequest(FakeRequest(), "test-user-id", answers, None, Some("ABC123"), true)

  private val unauthorised = controllers.routes.UnauthorisedController.onPageLoad().url
  private val recovery     = controllers.routes.JourneyRecoveryController.onPageLoad().url

  "AgentClientAuthorisationGuard" - {

    "must let the agent through when the backend confirms they have the client" in {
      val service = mock[HasClientService]
      when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
        .thenReturn(Future.successful(HasClient(status = true)))

      new AgentClientAuthorisationGuard(service).filter(request(withUtr)).futureValue mustBe None
      verify(service).getHasClient(eqTo(Some(1234567890L)))(any[HeaderCarrier]())
    }

    "must redirect to unauthorised when the backend says they do not have the client" in {
      val service = mock[HasClientService]
      when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
        .thenReturn(Future.successful(HasClient(status = false)))

      val result = new AgentClientAuthorisationGuard(service).filter(request(withUtr)).futureValue.value

      result.header.headers("Location") mustEqual unauthorised
    }

    "must redirect to unauthorised when no UTR is in the session" in {
      val service = mock[HasClientService]

      val result = new AgentClientAuthorisationGuard(service).filter(request(withoutUtr)).futureValue.value

      result.header.headers("Location") mustEqual unauthorised
      verifyNoInteractions(service)
    }

    "must redirect to journey recovery when the backend call fails" in {
      val service = mock[HasClientService]
      when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val result = new AgentClientAuthorisationGuard(service).filter(request(withUtr)).futureValue.value

      result.header.headers("Location") mustEqual recovery
    }
  }
}
