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

package pages.manageClient

import base.SpecBase
import models.UserAnswers
import models.manageClient.ClientList
class AgentSelectedClientPageSpec extends SpecBase {
  private val client = ClientList("1234567890", None, "Acme Ltd", None)

  "AgentSelectedClientPage" - {

    "must have the expected path and name" in {
      AgentSelectedClientPage.toString mustBe "agentSelectedClient"
      AgentSelectedClientPage.path.toString mustBe "/agentSelectedClient"
    }

    "must be stored in and read back from user answers" in {
      val answers = UserAnswers("id").set(AgentSelectedClientPage, client).success.value

      answers.get(AgentSelectedClientPage) mustBe Some(client)
    }

    "must return None when nothing has been stored" in {
      UserAnswers("id").get(AgentSelectedClientPage) mustBe None
    }
  }
}
