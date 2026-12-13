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

package repositories

import base.SpecBase
import config.FrontendAppConfig
import models.manageClient.ClientList
import models.session.{AgentActor, OrganisationActor}
import org.scalatestplus.mockito.MockitoSugar
import org.mockito.Mockito.when
import pages.manageClient.AgentSelectedClientPage
import play.api.libs.json.{Json, JsObject}
import org.mongodb.scala.bson.collection.immutable.Document
import org.mongodb.scala.model.Filters
import uk.gov.hmrc.mongo.test.DefaultPlayMongoRepositorySupport
import models.UserAnswers
import java.time.Clock
import scala.concurrent.{ExecutionContext, Future}

class SessionRepositorySpec extends SpecBase with DefaultPlayMongoRepositorySupport[UserAnswers] with MockitoSugar {
  private implicit val ec: ExecutionContext = ExecutionContext.global
  private val config = mock[FrontendAppConfig]
  when(config.cacheTtl).thenReturn(3600L)
  override protected val repository: SessionRepository = new SessionRepository(mongoComponent, config, Clock.systemUTC())
  private val client = ClientList("1234567890", None, "Acme Ltd", None)
  private val other = ClientList("0987654321", None, "Beta Ltd", None)

  "SessionRepository" - {
    "must isolate journeys and preserve session clients when updating one tab" in {
      val id = "isolation-session"
      repository.ensureSession(id, AgentActor(Some("agent"))).futureValue
      repository.setClients(id, Seq(client, other)).futureValue mustBe true
      val first = repository.addJourney(id).futureValue.value
      val second = repository.addJourney(id).futureValue.value
      first must not equal (second)
      repository.setJourneyAnswer(id, first, AgentSelectedClientPage, client).futureValue.value
      repository.setJourneyAnswer(id, second, AgentSelectedClientPage, other).futureValue.value
      repository.getJourneyAnswer(id, first, AgentSelectedClientPage).futureValue mustBe Some(client)
      repository.getJourneyAnswer(id, second, AgentSelectedClientPage).futureValue mustBe Some(other)
      repository.ensureSession(id, AgentActor(Some("agent"))).futureValue.clientLists mustBe Seq(client, other)
      repository.setClients(id, Seq(other)).futureValue mustBe true
      repository.getJourneyAnswer(id, first, AgentSelectedClientPage).futureValue mustBe Some(client)
    }
    "must merge answer fields without losing existing values" in {
      val id = "amend-session"
      repository.ensureSession(id, AgentActor(None)).futureValue
      val tab = repository.addJourney(id, Json.obj("section" -> Json.obj("a" -> 1, "b" -> 2))).futureValue.value
      val updated = repository.amendJourney(id, tab, "section", Json.obj("a" -> 3)).futureValue.value
      updated.answers mustBe Json.obj("section" -> Json.obj("a" -> 3, "b" -> 2))
    }
    "must store flattened journeys without wrapper fields" in {
      val id = "schema-session"
      repository.ensureSession(id, AgentActor(None)).futureValue
      repository.setClients(id, Seq(client)).futureValue mustBe true
      val tab = repository.addJourney(id, Json.obj("AgentSelectedClient" -> Json.toJson(client))).futureValue.value
      repository.amendJourney(id, tab, "accountingPeriod", Json.obj("start" -> "2025-04-01")).futureValue.value
      val raw = mongoComponent.database.getCollection[Document]("user-answers")
        .find(Filters.equal("_id", id)).head().futureValue
      val json = Json.parse(raw.toJson())
      json.as[JsObject].keys mustBe Set("_id", "actor", "clients", "journeys", "lastUpdated")
      val journey = (json \ "journeys" \ tab).as[JsObject]
      journey.keys mustBe Set("AgentSelectedClient", "accountingPeriod", "lastUpdated")
      (journey \ "accountingPeriod" \ "start").as[String] mustBe "2025-04-01"
    }

    "must omit clients for an organisation session" in {
      val id = "organisation-session"
      repository.ensureSession(id, OrganisationActor(Some(client.utr))).futureValue
      val tab = repository.addJourney(id, Json.obj("accountingPeriod" -> Json.obj("start" -> "2025-04-01"))).futureValue.value
      val raw = mongoComponent.database.getCollection[Document]("user-answers")
        .find(Filters.equal("_id", id)).head().futureValue
      val json = Json.parse(raw.toJson())
      json.as[JsObject].keys mustBe Set("_id", "actor", "journeys", "lastUpdated")
      (json \ "journeys" \ tab).as[JsObject].keys mustBe Set("accountingPeriod", "lastUpdated")
    }

    "must preserve concurrent updates to different journeys for the same client" in {
      val id = "concurrent-session"
      repository.ensureSession(id, AgentActor(None)).futureValue
      val initial = Json.obj("AgentSelectedClient" -> Json.toJson(client))
      val first = repository.addJourney(id, initial).futureValue.value
      val second = repository.addJourney(id, initial).futureValue.value
      first must not equal (second)
      val results = Future.sequence(Seq(
        repository.amendJourney(id, first, "accountingPeriod", Json.obj("start" -> "2025-04-01")),
        repository.amendJourney(id, second, "accountingPeriod", Json.obj("start" -> "2026-04-01"))
      )).futureValue
      results.forall(_.isDefined) mustBe true
      val session = repository.get(id).futureValue.value
      (session.journeys(first).answers \ "accountingPeriod" \ "start").as[String] mustBe "2025-04-01"
      (session.journeys(second).answers \ "accountingPeriod" \ "start").as[String] mustBe "2026-04-01"
      repository.getJourneyAnswer(id, first, AgentSelectedClientPage).futureValue mustBe Some(client)
      repository.getJourneyAnswer(id, second, AgentSelectedClientPage).futureValue mustBe Some(client)
    }

    "must remove answers and journeys without affecting another journey" in {
      val id = "remove-session"
      repository.ensureSession(id, AgentActor(None)).futureValue
      val first = repository.addJourney(id).futureValue.value
      val second = repository.addJourney(id).futureValue.value
      repository.setJourneyAnswer(id, first, AgentSelectedClientPage, client).futureValue.value
      repository.setJourneyAnswer(id, second, AgentSelectedClientPage, other).futureValue.value
      repository.removeJourneyAnswer(id, first, AgentSelectedClientPage).futureValue.value
      repository.getJourneyAnswer(id, first, AgentSelectedClientPage).futureValue mustBe None
      repository.removeJourney(id, first).futureValue mustBe true
      repository.getJourney(id, first).futureValue mustBe None
      repository.getJourneyAnswer(id, second, AgentSelectedClientPage).futureValue mustBe Some(other)
    }

    "must not access a journey belonging to another session" in {
      repository.ensureSession("owner-session", AgentActor(None)).futureValue
      repository.ensureSession("other-session", AgentActor(None)).futureValue
      val tab = repository.addJourney("owner-session").futureValue.value
      repository.getJourney("other-session", tab).futureValue mustBe None
      repository.setJourneyAnswer("other-session", tab, AgentSelectedClientPage, client).futureValue mustBe None
      repository.removeJourney("other-session", tab).futureValue mustBe false
      repository.getJourney("owner-session", tab).futureValue.isDefined mustBe true
    }

    "must return missing results for unknown sessions and journeys" in {
      repository.addJourney("missing-session").futureValue mustBe None
      repository.getJourney("missing-session", "tab").futureValue mustBe None
      repository.setJourneyAnswer("missing-session", "tab", AgentSelectedClientPage, client).futureValue mustBe None
      val id = "missing-journey-session"
      repository.ensureSession(id, AgentActor(None)).futureValue
      repository.setJourneyAnswer(id, "missing", AgentSelectedClientPage, client).futureValue mustBe None
      repository.getJourney(id, "A" * 43).futureValue mustBe None
      repository.amendJourney(id, "missing", "section", Json.obj("a" -> 1)).futureValue mustBe None
    }
  }
}