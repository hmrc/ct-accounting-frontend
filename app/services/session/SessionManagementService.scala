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

import models.*
import models.manageClient.ClientList
import models.session.{JourneyAnswers, SessionActor}
import play.api.libs.json.*
import queries.{Gettable, Settable}
import repositories.SessionRepository

import javax.inject.Inject
import scala.concurrent.Future

class SessionManagementService @Inject() (
  sessionRepository: SessionRepository
) {

  /** Deletes the entire session, including its journeys. */
  def clear(id: String): Future[Boolean] =
    sessionRepository.clear(id)

  /** Refreshes the session expiry timestamp. */
  def keepAlive(id: String): Future[Boolean] =
    sessionRepository.keepAlive(id)

  def ensureSession(
    sessionId: String,
    actor: SessionActor
  ): Future[UserAnswers] =
    sessionRepository.ensureSession(sessionId, actor)

  def get(sessionId: String): Future[Option[UserAnswers]] =
    sessionRepository.get(sessionId)
  def addClients(
    sessionId: String,
    clientLists: Seq[ClientList]
  ): Future[Boolean] =
    sessionRepository.addClients(sessionId, clientLists)

  def addJourney(
    sessionId: String,
    initialData: JsObject = Json.obj()
  ): Future[Option[String]] =
    sessionRepository.addJourney(sessionId, initialData)

  def getJourney(
    sessionId: String,
    journeyId: String
  ): Future[Option[JourneyAnswers]] =
    sessionRepository.getJourney(sessionId, journeyId)

  def amendJourney(
    sessionId: String,
    journeyId: String,
    section: String,
    data: JsObject
  ): Future[Option[JourneyAnswers]] =
    sessionRepository.amendJourney(
      sessionId,
      journeyId,
      section,
      data
    )

  def getJourneyAnswer[A](
    sessionId: String,
    journeyId: String,
    page: Gettable[A]
  )(implicit reads: Reads[A]): Future[Option[A]] =
    sessionRepository.getJourneyAnswer(
      sessionId,
      journeyId,
      page
    )

  def setJourneyAnswer[A](
    sessionId: String,
    journeyId: String,
    page: Settable[A],
    value: A
  )(implicit writes: Writes[A]): Future[Option[JourneyAnswers]] =
    sessionRepository.setJourneyAnswer(
      sessionId,
      journeyId,
      page,
      value
    )
}
