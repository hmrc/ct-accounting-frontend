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
import models.requests.{IdentifierRequest, OptionalDataRequest}
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import play.api.test.FakeRequest
import services.session.SessionManagementService

import scala.concurrent.{ExecutionContext, Future}

class DataRetrievalActionImplSpec extends SpecBase with MockitoSugar {

  implicit val ec: ExecutionContext = ExecutionContext.global

  class Harness(sessionService: SessionManagementService) extends DataRetrievalActionImpl(sessionService) {
    def run[A](request: IdentifierRequest[A]): Future[OptionalDataRequest[A]] = transform(request)
  }

  private val userId   = "test-user-id"
  private val utr      = "1234567890"
  private val agentRef = "ABC123"

  private val agentRequest = IdentifierRequest(FakeRequest(), userId, None, Some(agentRef))
  private val orgRequest   = IdentifierRequest(FakeRequest(), userId, Some(utr), None)

  "DataRetrievalAction" - {

    "when there is no data in the session repository" - {

      "must set userAnswers to None and keep the identifier fields for an agent" in {
        val sessionService = mock[SessionManagementService]
        when(sessionService.get(userId)).thenReturn(Future.successful(None))

        val result = new Harness(sessionService).run(agentRequest).futureValue

        result.userAnswers mustBe None
        result.userId mustBe userId
        result.utr mustBe None
        result.irAgentReference mustBe Some(agentRef)
      }

      "must set userAnswers to None and keep the identifier fields for an organisation" in {
        val sessionService = mock[SessionManagementService]
        when(sessionService.get(userId)).thenReturn(Future.successful(None))

        val result = new Harness(sessionService).run(orgRequest).futureValue

        result.userAnswers mustBe None
        result.utr mustBe Some(utr)
        result.irAgentReference mustBe None
      }
    }

    "when there is data in the session repository" - {

      "must build an OptionalDataRequest containing the user answers for an organisation" in {
        val answers        = UserAnswers(userId)
        val sessionService = mock[SessionManagementService]
        when(sessionService.get(userId)).thenReturn(Future.successful(Some(answers)))

        val result = new Harness(sessionService).run(orgRequest).futureValue

        result.userAnswers mustBe Some(answers)
        result.utr mustBe Some(utr)
        result.irAgentReference mustBe None
      }

      "must build an OptionalDataRequest containing the user answers for an agent" in {
        val answers        = UserAnswers(userId)
        val sessionService = mock[SessionManagementService]
        when(sessionService.get(userId)).thenReturn(Future.successful(Some(answers)))

        val result = new Harness(sessionService).run(agentRequest).futureValue

        result.userAnswers mustBe Some(answers)
        result.irAgentReference mustBe Some(agentRef)
      }
    }

    "must look the session up by the user id on the request" in {
      val sessionService = mock[SessionManagementService]
      when(sessionService.get(userId)).thenReturn(Future.successful(None))

      new Harness(sessionService).run(orgRequest).futureValue

      verify(sessionService, times(1)).get(userId)
      verifyNoMoreInteractions(sessionService)
    }

    "must pass through the underlying request" in {
      val fakeRequest    = FakeRequest()
      val request        = IdentifierRequest(fakeRequest, userId, Some(utr), None)
      val sessionService = mock[SessionManagementService]
      when(sessionService.get(userId)).thenReturn(Future.successful(None))

      new Harness(sessionService).run(request).futureValue.request mustBe fakeRequest
    }

    "must fail when the session repository fails" in {
      val sessionService = mock[SessionManagementService]
      when(sessionService.get(userId)).thenReturn(Future.failed(new RuntimeException("mongo down")))

      new Harness(sessionService).run(orgRequest).failed.futureValue.getMessage mustBe "mongo down"
    }
  }
}
