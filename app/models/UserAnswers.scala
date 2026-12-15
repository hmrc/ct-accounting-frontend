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

package models

import models.manageClient.ClientList
import models.session.{JourneyAnswers, SessionActor}
import play.api.libs.functional.syntax.*
import play.api.libs.json.*
import uk.gov.hmrc.mongo.play.json.formats.MongoJavatimeFormats

import java.time.Instant

final case class UserAnswers(
  id: String,
  lastUpdated: Instant = Instant.now,
  actor: Option[SessionActor] = None,
  clientLists: Seq[ClientList] = Seq.empty,
  journeys: Map[String, JourneyAnswers] = Map.empty
) {

  def journeyAnswers(journeyId: String): Option[JourneyAnswers] =
    journeys.get(journeyId)
}

object UserAnswers {

  private val instantFormat =
    MongoJavatimeFormats.instantFormat

  val reads: Reads[UserAnswers] =
    (
      (__ \ "_id").read[String] and
        (__ \ "lastUpdated").read(instantFormat) and
        (__ \ "actor").readNullable[SessionActor] and
        (__ \ "clients")
          .readWithDefault[Seq[ClientList]](Seq.empty) and
        (__ \ "journeys")
          .read[Map[String, JourneyAnswers]]
    )(UserAnswers.apply)

  val writes: OWrites[UserAnswers] = OWrites { ua =>
    Json.obj(
      "_id"         -> ua.id,
      "lastUpdated" -> Json.toJson(ua.lastUpdated)(instantFormat),
      "journeys"    -> ua.journeys
    ) ++
      ua.actor.fold(Json.obj()) { actor =>
        Json.obj("actor" -> actor)
      } ++
      (if (ua.clientLists.nonEmpty)
         Json.obj("clients" -> ua.clientLists)
       else
         Json.obj())
  }

  implicit val format: OFormat[UserAnswers] =
    OFormat(reads, writes)
}
