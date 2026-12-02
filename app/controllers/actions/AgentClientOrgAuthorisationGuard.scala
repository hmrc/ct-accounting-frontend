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

import models.requests.DataRequest
import play.api.mvc.{ActionFilter, Result}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

/** For pages used by both organisations and agents. Organisations have no client to check, so they pass straight
  * through. Agents are handed to the mandatory client check in AgentClientAuthorisationGuard.
  */
@Singleton
class AgentClientOrgAuthorisationGuard @Inject() (
  agentClientAuthorisationGuard: AgentClientAuthorisationGuard
)(implicit val executionContext: ExecutionContext)
    extends ActionFilter[DataRequest] {

  def filter[A](request: DataRequest[A]): Future[Option[Result]] =
    if (request.isAgent) {
      agentClientAuthorisationGuard.filter(request)
    } else {
      Future.successful(None)
    }
}
