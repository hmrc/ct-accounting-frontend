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
import repositories.SessionRepository

import scala.concurrent.{ExecutionContext, Future}

class DataRetrievalActionImplSpec extends SpecBase with MockitoSugar {

  implicit val ec: ExecutionContext = ExecutionContext.global

  class Harness(repo: SessionRepository) extends DataRetrievalActionImpl(repo) {
    def run[A](request: IdentifierRequest[A]): Future[OptionalDataRequest[A]] = transform(request)
  }

  private val agentRequest =
    IdentifierRequest(FakeRequest(), "test-user-id", None, Some("ABC123"), true)

  "DataRetrievalAction" - {

    "when there is no data in the session repository" - {

      "must set userAnswers to None and keep the identifier fields" in {
        val repo = mock[SessionRepository]
        when(repo.get("test-user-id")).thenReturn(Future.successful(None))

        val result = new Harness(repo).run(agentRequest).futureValue

        result.userAnswers mustBe None
        result.userId mustBe "test-user-id"
        result.irAgentReference mustBe Some("ABC123")
        result.isAgent mustBe true
      }
    }

    "when there is data in the session repository" - {

      "must build an OptionalDataRequest containing the user answers" in {
        val answers = UserAnswers("test-user-id")
        val repo    = mock[SessionRepository]
        when(repo.get("test-user-id")).thenReturn(Future.successful(Some(answers)))

        val orgRequest = IdentifierRequest(FakeRequest(), "test-user-id", Some("1234567890"), None, false)
        val result     = new Harness(repo).run(orgRequest).futureValue

        result.userAnswers mustBe Some(answers)
        result.utr mustBe Some("1234567890")
        result.isAgent mustBe false
      }
    }
  }
}
