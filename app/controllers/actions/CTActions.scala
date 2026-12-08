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

import models.requests.{DataRequest, IdentifierRequest}
import play.api.mvc.*
import play.api.mvc.Results.Redirect

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class CTActions @Inject() (
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  agentClientOrgGuard: AgentClientOrgAuthorisationGuard
)(implicit ec: ExecutionContext) {

  /** Journeys shared by org and agent: identify -> getData -> requireData -> agentClientOrgGuard */
  def authorised: ActionBuilder[DataRequest, AnyContent] =
    identify andThen getData andThen requireData andThen agentClientOrgGuard

  /** Agent pages with no selected client yet (all clients list, select client) */
  def agentSession: ActionBuilder[DataRequest, AnyContent] =
    identify andThen agentOnly andThen getData andThen requireData

  /** Agent pages for the selected client (view client): same guard as the shared journeys */
  def agentClient: ActionBuilder[DataRequest, AnyContent] = agentSession andThen agentClientOrgGuard

  private val agentOnly: ActionFilter[IdentifierRequest] = new ActionFilter[IdentifierRequest] {
    override protected def executionContext: ExecutionContext                               = ec
    override protected def filter[A](request: IdentifierRequest[A]): Future[Option[Result]] =
      Future.successful(
        if (request.irAgentReference.isDefined) None
        else Some(Redirect(controllers.routes.UnauthorisedController.onPageLoad()))
      )
  }
}
