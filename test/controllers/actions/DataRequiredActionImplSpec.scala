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
import models.requests.{DataRequest, OptionalDataRequest}
import play.api.http.Status.SEE_OTHER
import play.api.mvc.Result
import play.api.test.FakeRequest

import scala.concurrent.{ExecutionContext, Future}

class DataRequiredActionImplSpec extends SpecBase {

  implicit val ec: ExecutionContext = ExecutionContext.global

  class Harness extends DataRequiredActionImpl() {
    def run[A](request: OptionalDataRequest[A]): Future[Either[Result, DataRequest[A]]] = refine(request)
  }

  private val userId         = "test-user-id"
  private val sessionUtr     = "1234567890"
  private val requestUtr     = "9999999999"
  private val agentRef       = "ABC123"
  private val emptyAnswers   = UserAnswers(userId)
  private val answersWithUtr = sessionWithClient(userId, sessionUtr)

  private val recoveryUrl = controllers.routes.JourneyRecoveryController.onPageLoad().url

  "DataRequiredAction" - {

    "when there is no data in the request" - {

      "must redirect an organisation to the journey recovery page" in {
        val request = OptionalDataRequest(FakeRequest("GET", "/?journeyId=tab-1"), userId, None, Some(requestUtr), None)

        val result = new Harness().run(request).futureValue

        result.isLeft mustBe true
        val redirect = result.swap.toOption.value
        redirect.header.status mustBe SEE_OTHER
        redirect.header.headers("Location") mustEqual recoveryUrl
      }

      "must redirect an agent to the journey recovery page" in {
        val request = OptionalDataRequest(FakeRequest("GET", "/?journeyId=tab-1"), userId, None, None, Some(agentRef))

        val result = new Harness().run(request).futureValue

        result.isLeft mustBe true
        result.swap.toOption.value.header.headers("Location") mustEqual recoveryUrl
      }
    }

    "when there is data in the request" - {

      "for an agent" - {

        "must take the UTR from the client stored in the session" in {
          val request = OptionalDataRequest(
            FakeRequest("GET", "/?journeyId=tab-1"),
            userId,
            Some(answersWithUtr),
            None,
            Some(agentRef)
          )

          val result = new Harness().run(request).futureValue.toOption.value

          result.userAnswers mustBe answersWithUtr
          result.utr mustBe Some(sessionUtr)
          result.irAgentReference mustBe Some(agentRef)
        }

        "must ignore the request UTR and use the session one" in {
          val request =
            OptionalDataRequest(
              FakeRequest("GET", "/?journeyId=tab-1"),
              userId,
              Some(answersWithUtr),
              Some(requestUtr),
              Some(agentRef)
            )

          new Harness().run(request).futureValue.toOption.value.utr mustBe Some(sessionUtr)
        }

        "must leave the UTR empty when no client has been picked" in {
          val request = OptionalDataRequest(
            FakeRequest("GET", "/?journeyId=tab-1"),
            userId,
            Some(emptyAnswers),
            None,
            Some(agentRef)
          )

          new Harness().run(request).futureValue.toOption.value.utr mustBe None
        }

        "must not fall back to the request UTR when no client has been picked" in {
          val request =
            OptionalDataRequest(
              FakeRequest("GET", "/?journeyId=tab-1"),
              userId,
              Some(emptyAnswers),
              Some(requestUtr),
              Some(agentRef)
            )

          new Harness().run(request).futureValue.toOption.value.utr mustBe None
        }
      }

      "for an organisation" - {

        "must use the UTR from the request" in {
          val request = OptionalDataRequest(
            FakeRequest("GET", "/?journeyId=tab-1"),
            userId,
            Some(emptyAnswers),
            Some(sessionUtr),
            None
          )

          val result = new Harness().run(request).futureValue.toOption.value

          result.utr mustBe Some(sessionUtr)
          result.irAgentReference mustBe None
        }

        "must not use the session UTR" in {
          val request =
            OptionalDataRequest(FakeRequest("GET", "/?journeyId=tab-1"), userId, Some(answersWithUtr), None, None)

          new Harness().run(request).futureValue.toOption.value.utr mustBe None
        }

        "must prefer the request UTR over the session UTR" in {
          val request =
            OptionalDataRequest(
              FakeRequest("GET", "/?journeyId=tab-1"),
              userId,
              Some(answersWithUtr),
              Some(requestUtr),
              None
            )

          new Harness().run(request).futureValue.toOption.value.utr mustBe Some(requestUtr)
        }
      }

      "must pass through the userId, user answers and underlying request" in {
        val fakeRequest = FakeRequest("GET", "/?journeyId=tab-1")
        val request     = OptionalDataRequest(fakeRequest, userId, Some(answersWithUtr), None, None)

        val result = new Harness().run(request).futureValue.toOption.value

        result.userId mustBe userId
        result.userAnswers mustBe answersWithUtr
        result.request mustBe fakeRequest
      }
    }
  }
}
