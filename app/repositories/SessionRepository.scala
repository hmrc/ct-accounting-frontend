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

import config.FrontendAppConfig
import models.UserAnswers
import models.manageClient.ClientList
import models.session.{JourneyAnswers, SessionActor}
import org.mongodb.scala.bson.conversions.Bson
import org.mongodb.scala.model.*
import play.api.libs.json.*
import queries.{Gettable, Settable}
import uk.gov.hmrc.mdc.Mdc
import uk.gov.hmrc.mongo.MongoComponent
import uk.gov.hmrc.mongo.play.json.formats.MongoJavatimeFormats
import uk.gov.hmrc.mongo.play.json.{Codecs, PlayMongoRepository}

import java.security.SecureRandom
import java.time.{Clock, Instant}
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success}

@Singleton
class SessionRepository @Inject() (
  mongoComponent: MongoComponent,
  appConfig: FrontendAppConfig,
  clock: Clock
)(implicit ec: ExecutionContext)
    extends PlayMongoRepository[UserAnswers](
      collectionName = "user-answers",
      mongoComponent = mongoComponent,
      domainFormat = UserAnswers.format,
      indexes = Seq(
        IndexModel(
          Indexes.ascending("lastUpdated"),
          IndexOptions()
            .name("lastUpdatedIdx")
            .expireAfter(
              appConfig.cacheTtl,
              TimeUnit.SECONDS
            )
        )
      )
    ) {

  implicit val instantFormat: Format[Instant] =
    MongoJavatimeFormats.instantFormat

  private val random = new SecureRandom()

  private def byId(id: String): Bson =
    Filters.equal("_id", id)

  private def nowBson(now: Instant) =
    Codecs.toBson(now)

  private def validJourneyId(journeyId: String): Boolean =
    journeyId.matches("[A-Za-z0-9_-]{43}")

  private def validFieldName(field: String): Boolean =
    field.nonEmpty &&
      !field.contains(".") &&
      !field.contains("$") &&
      !field.contains('\u0000')

  /** Generates a 43-character URL-safe journey ID. */
  private def newJourneyId(): String = {

    val bytes = new Array[Byte](32)

    random.nextBytes(bytes)

    Base64.getUrlEncoder.withoutPadding
      .encodeToString(bytes)
  }

  /** Refreshes the session expiry timestamp. */
  def keepAlive(id: String): Future[Boolean] =
    collection
      .updateOne(
        filter = byId(id),
        update = Updates.set(
          "lastUpdated",
          nowBson(Instant.now(clock))
        )
      )
      .toFuture()
      .map(_.getMatchedCount > 0)

  /** Retrieves the session and refreshes its expiry timestamp in a single database operation.
    */
  def get(id: String): Future[Option[UserAnswers]] =
    Mdc.preservingMdc {
      collection
        .findOneAndUpdate(
          filter = byId(id),
          update = Updates.set(
            "lastUpdated",
            nowBson(Instant.now(clock))
          ),
          options = FindOneAndUpdateOptions()
            .returnDocument(ReturnDocument.AFTER)
        )
        .toFutureOption()
    }

  /** Deletes the entire session, including its journeys. */
  def clear(id: String): Future[Boolean] =
    collection
      .deleteOne(byId(id))
      .toFuture()
      .map(_ => true)

  /** Creates a session if one does not already exist.
    *
    * Existing clients and journeys are left untouched.
    */
  def ensureSession(
    id: String,
    actor: SessionActor
  ): Future[UserAnswers] =
    collection
      .findOneAndUpdate(
        filter = byId(id),
        update = Updates.combine(
          Updates.set(
            "actor",
            Codecs.toBson(actor)
          ),
          Updates.set(
            "lastUpdated",
            nowBson(Instant.now(clock))
          ),
          Updates.setOnInsert(
            "journeys",
            Codecs.toBson(Json.obj())
          )
        ),
        options = FindOneAndUpdateOptions()
          .upsert(true)
          .returnDocument(ReturnDocument.AFTER)
      )
      .toFuture()

  /** Replaces the session's client list. */
  def setClients(
    id: String,
    clientLists: Seq[ClientList]
  )(implicit writes: Writes[ClientList]): Future[Boolean] =
    collection
      .updateOne(
        filter = byId(id),
        update = Updates.combine(
          Updates.set(
            "clients",
            Codecs.toBson(clientLists)
          ),
          Updates.set(
            "lastUpdated",
            nowBson(Instant.now(clock))
          )
        )
      )
      .toFuture()
      .map(_.getMatchedCount > 0)

  /** Adds clients to the existing session client list. */
  def addClients(
    id: String,
    clientLists: Seq[ClientList]
  )(implicit writes: Writes[ClientList]): Future[Boolean] = {

    val now = Instant.now(clock)

    collection
      .updateOne(
        filter = byId(id),
        update = Updates.combine(
          Updates.addEachToSet(
            "clients",
            clientLists.map(c => Codecs.toBson(c))*
          ),
          Updates.set(
            "lastUpdated",
            nowBson(now)
          )
        )
      )
      .toFuture()
      .map(_.getMatchedCount > 0)
  }

  /** Creates a new journey with a generated random ID.
    *
    * Returns None if the session does not exist.
    */
  def addJourney(
    id: String,
    initialAnswers: JsObject = Json.obj()
  ): Future[Option[String]] = {

    val journeyId = newJourneyId()
    val now       = Instant.now(clock)

    val base = s"journeys.$journeyId"

    if (
      initialAnswers.keys.contains("lastUpdated") ||
      !initialAnswers.keys.forall(validFieldName)
    ) {
      Future.failed(
        new IllegalArgumentException(
          "Invalid initial journey answer fields"
        )
      )
    } else {
      val journey = JourneyAnswers(answers = initialAnswers, lastUpdated = now)
      collection
        .updateOne(
          filter = Filters.and(
            byId(id),
            Filters.exists(base, false)
          ),
          update = Updates.combine(
            Updates.set(
              base,
              Codecs.toBson(journey)
            ),
            Updates.set(
              "lastUpdated",
              nowBson(now)
            )
          )
        )
        .toFuture()
        .map { result =>
          if (result.getMatchedCount > 0)
            Some(journeyId)
          else
            None
        }
    }
  }

  /** Retrieves a specific journey from the session. */
  def getJourney(
    id: String,
    journeyId: String
  ): Future[Option[JourneyAnswers]] =
    if (!validJourneyId(journeyId)) {
      Future.successful(None)
    } else {
      get(id)
        .map(_.flatMap(_.journeyAnswers(journeyId)))
    }

  /** Merges answers into a named object within a journey.
    *
    * Existing keys not supplied in answerValues are retained. Other journeys remain untouched.
    */
  def amendJourney(
    id: String,
    journeyId: String,
    section: String,
    answerValues: JsObject
  ): Future[Option[JourneyAnswers]] =
    if (
      !validJourneyId(journeyId) ||
      !validFieldName(section) ||
      section == "lastUpdated" ||
      !answerValues.keys.forall(validFieldName)
    ) {
      Future.successful(None)
    } else {

      val now  = Instant.now(clock)
      val base = s"journeys.$journeyId"

      val fieldUpdates: Seq[Bson] =
        answerValues.fields.toSeq.map { case (key, value) =>
          Updates.set(
            s"$base.$section.$key",
            Codecs.toBson(value)
          )
        }

      val updates: Seq[Bson] =
        fieldUpdates ++ Seq(
          Updates.set(
            s"$base.lastUpdated",
            nowBson(now)
          ),
          Updates.set(
            "lastUpdated",
            nowBson(now)
          )
        )

      collection
        .findOneAndUpdate(
          filter = Filters.and(
            byId(id),
            Filters.exists(base)
          ),
          update = Updates.combine(updates*),
          options = FindOneAndUpdateOptions()
            .returnDocument(ReturnDocument.AFTER)
        )
        .toFutureOption()
        .map(_.flatMap(_.journeyAnswers(journeyId)))
    }

  /** Sets an answer within an existing journey.
    *
    * Runs the page cleanup logic before persisting.
    */
  def setJourneyAnswer[A](
    id: String,
    journeyId: String,
    page: Settable[A],
    value: A
  )(implicit writes: Writes[A]): Future[Option[JourneyAnswers]] =
    getJourney(id, journeyId).flatMap {

      case None =>
        Future.successful(None)

      case Some(journey) =>
        journey.set(page, value) match {

          case Failure(_) =>
            Future.successful(None)

          case Success(updated) =>
            persistJourney(
              id,
              journeyId,
              journey,
              updated
            )
        }
    }

  /** Retrieves a specific page answer from a journey. */
  def getJourneyAnswer[A](
    id: String,
    journeyId: String,
    page: Gettable[A]
  )(implicit reads: Reads[A]): Future[Option[A]] =
    getJourney(id, journeyId)
      .map(_.flatMap(_.get(page)))

  /** Removes a page answer from an existing journey.
    *
    * Runs the page cleanup logic before persisting.
    */
  def removeJourneyAnswer[A](
    id: String,
    journeyId: String,
    page: Settable[A]
  ): Future[Option[JourneyAnswers]] =
    getJourney(id, journeyId).flatMap {

      case None =>
        Future.successful(None)

      case Some(journey) =>
        journey.remove(page) match {

          case Failure(_) =>
            Future.successful(None)

          case Success(updated) =>
            persistJourney(
              id,
              journeyId,
              journey,
              updated
            )
        }
    }

  /** Persists changes to a single journey.
    *
    * The original journey is included in the filter to prevent overwriting concurrent changes to that journey.
    */
  private def persistJourney(
    id: String,
    journeyId: String,
    original: JourneyAnswers,
    updated: JourneyAnswers
  ): Future[Option[JourneyAnswers]] = {

    val now = Instant.now(clock)

    val journey =
      updated.copy(lastUpdated = now)

    val base = s"journeys.$journeyId"

    collection
      .updateOne(
        filter = Filters.and(
          byId(id),
          Filters.equal(
            base,
            Codecs.toBson(original)
          )
        ),
        update = Updates.combine(
          Updates.set(
            base,
            Codecs.toBson(journey)
          ),
          Updates.set(
            "lastUpdated",
            nowBson(now)
          )
        )
      )
      .toFuture()
      .map { result =>
        if (result.getMatchedCount > 0)
          Some(journey)
        else
          None
      }
  }

  /** Removes a specific journey without affecting the remaining journeys in the session.
    */
  def removeJourney(
    id: String,
    journeyId: String
  ): Future[Boolean] =
    if (!validJourneyId(journeyId)) {
      Future.successful(false)
    } else {

      val base = s"journeys.$journeyId"

      collection
        .updateOne(
          filter = Filters.and(
            byId(id),
            Filters.exists(base)
          ),
          update = Updates.combine(
            Updates.unset(base),
            Updates.set(
              "lastUpdated",
              nowBson(Instant.now(clock))
            )
          )
        )
        .toFuture()
        .map(_.getMatchedCount > 0)
    }
}
