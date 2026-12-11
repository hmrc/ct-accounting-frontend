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

package models.session

import models.*
import play.api.libs.json.*
import queries.{Gettable, Settable}
import uk.gov.hmrc.mongo.play.json.formats.MongoJavatimeFormats

import java.time.Instant
import scala.util.{Failure, Success, Try}

final case class JourneyAnswers(
  answers: JsObject = Json.obj(),
  lastUpdated: Instant = Instant.now
) {

  require(!answers.keys.contains("lastUpdated"), "lastUpdated is reserved journey metadata")

  private def reserved(path: JsPath): Boolean =
    path.path.headOption.exists {
      case KeyPathNode("lastUpdated") => true
      case _                          => false
    }

  def get[A](page: Gettable[A])(implicit
    reads: Reads[A]
  ): Option[A] =
    Reads
      .optionNoError(Reads.at(page.path))
      .reads(answers)
      .getOrElse(None)

  def set[A](page: Settable[A], value: A)(implicit
    writes: Writes[A]
  ): Try[JourneyAnswers] = {

    if (reserved(page.path)) return Failure(new IllegalArgumentException("Reserved journey field"))
    val updatedAnswers =
      answers.setObject(page.path, Json.toJson(value)) match {
        case JsSuccess(jsValue, _) =>
          Success(jsValue)

        case JsError(errors) =>
          Failure(JsResultException(errors))
      }

    updatedAnswers.flatMap { updated =>
      page.cleanup(
        Some(value),
        copy(answers = updated)
      )
    }
  }

  def remove[A](page: Settable[A]): Try[JourneyAnswers] = {

    if (reserved(page.path)) return Failure(new IllegalArgumentException("Reserved journey field"))

    val updatedAnswers =
      answers.removeObject(page.path) match {
        case JsSuccess(jsValue, _) =>
          Success(jsValue)

        case JsError(_) =>
          Success(answers)
      }

    updatedAnswers.flatMap { updated =>
      page.cleanup(
        None,
        copy(answers = updated)
      )
    }
  }
}

object JourneyAnswers {

  private val instantFormat =
    MongoJavatimeFormats.instantFormat

  val reads: Reads[JourneyAnswers] = Reads {

    case obj: JsObject =>
      (obj \ "lastUpdated")
        .validate[Instant](instantFormat)
        .map { lastUpdated =>
          JourneyAnswers(
            answers = obj - "lastUpdated",
            lastUpdated = lastUpdated
          )
        }

    case _ =>
      JsError("Expected a journey JSON object")
  }

  val writes: OWrites[JourneyAnswers] = OWrites { journey =>
    (journey.answers - "lastUpdated") ++
      Json.obj(
        "lastUpdated" ->
          Json.toJson(journey.lastUpdated)(instantFormat)
      )
  }

  implicit val format: OFormat[JourneyAnswers] =
    OFormat(reads, writes)
}
