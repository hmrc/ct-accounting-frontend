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
import org.mockito.Mockito.{verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.manageClient.UtrQuery
import play.api.test.FakeRequest
import services.agentValidation.HasClientService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class AgentClientOrgAuthorisationGuardSpec extends SpecBase with MockitoSugar {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private val userId     = "test-user-id"
  private val agentRef   = Some("AGENTREFFF")
  private val withUtr    = UserAnswers(userId).set(UtrQuery, "1234567890").success.value
  private val withoutUtr = UserAnswers(userId)
  private val badUtr     = UserAnswers(userId).set(UtrQuery, "not-a-number").success.value

  private def request(answers: UserAnswers, irAgentReference: Option[String] = None) =
    DataRequest(FakeRequest(), userId, answers, None, irAgentReference)

  private def guardWith(service: HasClientService) =
    new AgentClientOrgAuthorisationGuard(service)

  private val unauthorised    = controllers.routes.UnauthorisedController.onPageLoad().url
  private val journeyRecovery = controllers.routes.JourneyRecoveryController.onPageLoad().url

  "AgentClientOrgAuthorisationGuard" - {

    "for an organisation" - {

      "must let them through without calling the backend" in {
        val service = mock[HasClientService]

        guardWith(service).filter(request(withoutUtr)).futureValue mustBe None
        verifyNoInteractions(service)
      }

      "must let them through without calling the backend even if the session has a UTR" in {
        val service = mock[HasClientService]

        guardWith(service).filter(request(withUtr)).futureValue mustBe None
        verifyNoInteractions(service)
      }
    }

    "for an agent" - {

      "must let them through when the backend confirms they have the client" in {
        val service = mock[HasClientService]
        when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
          .thenReturn(Future.successful(HasClient(status = true)))

        guardWith(service).filter(request(withUtr, agentRef)).futureValue mustBe None
      }

      "must call the backend with the UTR from the session as a Long" in {
        val service = mock[HasClientService]
        when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
          .thenReturn(Future.successful(HasClient(status = true)))

        guardWith(service).filter(request(withUtr, agentRef)).futureValue mustBe None

        verify(service).getHasClient(eqTo(Some(1234567890L)))(any[HeaderCarrier]())
      }

      "must redirect to unauthorised when the backend says they do not have the client" in {
        val service = mock[HasClientService]
        when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
          .thenReturn(Future.successful(HasClient(status = false)))

        val result = guardWith(service).filter(request(withUtr, agentRef)).futureValue.value

        result.header.headers("Location") mustEqual unauthorised
      }

      "must redirect to unauthorised when no client has been picked" in {
        val service = mock[HasClientService]

        val result = guardWith(service).filter(request(withoutUtr, agentRef)).futureValue.value

        result.header.headers("Location") mustEqual unauthorised
        verifyNoInteractions(service)
      }

      "must pass None to the backend when the stored UTR is not numeric" in {
        val service = mock[HasClientService]
        when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
          .thenReturn(Future.successful(HasClient(status = false)))

        val result = guardWith(service).filter(request(badUtr, agentRef)).futureValue.value

        result.header.headers("Location") mustEqual unauthorised
        verify(service).getHasClient(eqTo(None: Option[Long]))(any[HeaderCarrier]())
      }

      "must redirect to journey recovery when the backend call fails" in {
        val service = mock[HasClientService]
        when(service.getHasClient(any[Option[Long]]())(any[HeaderCarrier]()))
          .thenReturn(Future.failed(new RuntimeException("boom")))

        val result = guardWith(service).filter(request(withUtr, agentRef)).futureValue.value

        result.header.headers("Location") mustEqual journeyRecovery
      }
    }
  }
}
