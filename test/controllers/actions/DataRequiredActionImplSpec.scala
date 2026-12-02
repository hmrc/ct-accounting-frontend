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
import pages.manageClient.UtrQuery
import play.api.mvc.Result
import play.api.test.FakeRequest

import scala.concurrent.{ExecutionContext, Future}

class DataRequiredActionImplSpec extends SpecBase {

  implicit val ec: ExecutionContext = ExecutionContext.global

  class Harness extends DataRequiredActionImpl() {
    def run[A](request: OptionalDataRequest[A]): Future[Either[Result, DataRequest[A]]] = refine(request)
  }

  private val emptyAnswers   = UserAnswers("test-user-id")
  private val answersWithUtr = emptyAnswers.set(UtrQuery, "1234567890").success.value

  "DataRequiredAction" - {

    "when there is no data in the request" - {

      "must redirect to the journey recovery page" in {
        val request = OptionalDataRequest(FakeRequest(), "test-user-id", None, None, None, false)

        val result = new Harness().run(request).futureValue

        result.isLeft mustBe true
        result.swap.toOption.value.header.headers("Location") mustEqual
          controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "when there is data in the request" - {

      "must take an agent's UTR from the client stored in the session" in {
        val request =
          OptionalDataRequest(FakeRequest(), "test-user-id", Some(answersWithUtr), None, Some("ABC123"), true)

        val result = new Harness().run(request).futureValue.toOption.value

        result.userAnswers mustBe answersWithUtr
        result.utr mustBe Some("1234567890")
        result.irAgentReference mustBe Some("ABC123")
        result.isAgent mustBe true
      }

      "must leave an agent's UTR empty when no client has been picked" in {
        val request = OptionalDataRequest(FakeRequest(), "test-user-id", Some(emptyAnswers), None, Some("ABC123"), true)

        new Harness().run(request).futureValue.toOption.value.utr mustBe None
      }

      "must use an organisation's UTR from the request" in {
        val request =
          OptionalDataRequest(FakeRequest(), "test-user-id", Some(emptyAnswers), Some("1234567890"), None, false)

        val result = new Harness().run(request).futureValue.toOption.value

        result.utr mustBe Some("1234567890")
        result.isAgent mustBe false
      }

      "must not use the session UTR for an organisation" in {
        val request = OptionalDataRequest(FakeRequest(), "test-user-id", Some(answersWithUtr), None, None, false)

        new Harness().run(request).futureValue.toOption.value.utr mustBe None
      }
    }
  }
}
