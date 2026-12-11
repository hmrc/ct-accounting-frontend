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

package base

import controllers.actions.*
import models.UserAnswers
import models.agentValidation.HasClient
import models.manageClient.ClientList
import models.session.JourneyAnswers
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import play.api.libs.json.Json
import services.agentValidation.HasClientService
import services.session.SessionManagementService

import java.time.Instant
import scala.concurrent.{ExecutionContext, Future}

trait CTActionsBase extends MockitoSugar {

  protected val journeyId: String = "tab-1"

  protected val withUtr: UserAnswers =
    UserAnswers(
      id = "test-user-id",
      journeys = Map(
        journeyId -> JourneyAnswers(
          Json.obj(
            "AgentSelectedClient" -> Json.toJson(
              ClientList(
                utr = "1234567890",
                companyRegNo = None,
                companyName = "Acme Ltd",
                agentOwnRef = None
              )
            )
          ),
          Instant.now
        )
      )
    )

  protected val noUtr: UserAnswers = UserAnswers("test-user-id")

  protected val clientFound: Future[HasClient] =
    Future.successful(HasClient(status = true))

  protected val clientNotFound: Future[HasClient] =
    Future.successful(HasClient(status = false))

  protected val unauthorisedUrl: String =
    controllers.routes.UnauthorisedController.onPageLoad().url

  protected val journeyRecoveryUrl: String =
    controllers.routes.JourneyRecoveryController.onPageLoad().url

  protected def ctActionsFor(
    isAgent: Boolean,
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound
  )(implicit ec: ExecutionContext): CTActions = {

    val sessionService = mock[SessionManagementService]

    when(sessionService.get(any[String]()))
      .thenReturn(Future.successful(answers))

    val hasClientService = mock[HasClientService]

    when(hasClientService.getHasClient(any())(any()))
      .thenReturn(hasClient)

    new CTActions(
      new StubIdentifierAction(
        irAgentReference = if (isAgent) Some("ABC123") else None
      ),
      new DataRetrievalActionImpl(sessionService),
      new DataRequiredActionImpl(),
      new AgentClientOrgAuthorisationGuard(hasClientService)
    )
  }
}
