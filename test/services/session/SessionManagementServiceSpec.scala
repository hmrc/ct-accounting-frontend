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

package services.session

import base.SpecBase
import models.manageClient.ClientList
import models.session.JourneyAnswers
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.manageClient.AgentSelectedClientPage
import play.api.libs.json.Json
import repositories.SessionRepository

import java.time.Instant
import scala.concurrent.Future

class SessionManagementServiceSpec extends SpecBase with MockitoSugar {
  private val client  = ClientList(
    utr = "1234567890",
    companyRegNo = None,
    companyName = "Acme Ltd",
    agentOwnRef = None
  )
  private val data    = Json.obj("AgentSelectedClient" -> Json.toJson(client))
  private val journey = JourneyAnswers(data, Instant.now)

  "SessionManagementService" - {
    "must delegate adding clients" in {
      val repo = mock[SessionRepository]
      when(repo.addClients("session", Seq(client))).thenReturn(Future.successful(true))
      new SessionManagementService(repo).addClients("session", Seq(client)).futureValue mustBe true
    }
    "must delegate journey creation" in {
      val repo = mock[SessionRepository]
      when(repo.addJourney("session", data)).thenReturn(Future.successful(Some("tab")))
      new SessionManagementService(repo).addJourney("session", data).futureValue mustBe Some("tab")
    }
    "must delegate journey retrieval and preserve missing results" in {
      val repo    = mock[SessionRepository]
      when(repo.getJourney("session", "tab")).thenReturn(Future.successful(Some(journey)))
      when(repo.getJourney("session", "missing")).thenReturn(Future.successful(None))
      val service = new SessionManagementService(repo)
      service.getJourney("session", "tab").futureValue mustBe Some(journey)
      service.getJourney("session", "missing").futureValue mustBe None
    }
    "must delegate section amendments" in {
      val repo    = mock[SessionRepository]
      val section = Json.obj("companyName" -> "Acme Ltd")
      when(repo.amendJourney("session", "tab", "AgentSelectedClient", section))
        .thenReturn(Future.successful(Some(journey)))
      new SessionManagementService(repo)
        .amendJourney("session", "tab", "AgentSelectedClient", section)
        .futureValue mustBe Some(journey)
    }
    "must delegate reading and writing journey answers" in {
      val repo    = mock[SessionRepository]
      when(repo.getJourneyAnswer("session", "tab", AgentSelectedClientPage)).thenReturn(Future.successful(Some(client)))
      when(repo.setJourneyAnswer("session", "tab", AgentSelectedClientPage, client))
        .thenReturn(Future.successful(Some(journey)))
      val service = new SessionManagementService(repo)
      service.getJourneyAnswer("session", "tab", AgentSelectedClientPage).futureValue mustBe Some(client)
      service.setJourneyAnswer("session", "tab", AgentSelectedClientPage, client).futureValue mustBe Some(journey)
    }
  }
}
