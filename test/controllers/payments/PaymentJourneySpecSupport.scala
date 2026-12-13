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

package controllers.payments

import base.SpecBase
import controllers.actions.*
import models.UserAnswers
import models.agentValidation.HasClient
import models.manageClient.ClientList
import models.session.JourneyAnswers
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import pages.manageClient.AgentSelectedClientPage
import services.agentValidation.HasClientService
import services.session.SessionManagementService
import scala.concurrent.{ExecutionContext, Future}

trait PaymentJourneySpecSupport extends MockitoSugar { self: SpecBase =>
  protected val paymentUrlConfig                                        = Map(
    "urls.management-frontend.host"         -> "http://localhost:11201",
    "urls.management-frontend.context-path" -> "/ct-management",
    "urls.accounting-frontend.host"         -> "http://localhost:11200",
    "urls.accounting-frontend.context-path" -> "/corporation-tax/ct-accounting"
  )
  protected val journeyId                                               = "payment-journey"
  protected val clientFound                                             = Future.successful(HasClient(status = true))
  protected val clientNotFound                                          = Future.successful(HasClient(status = false))
  protected val unauthorisedUrl                                         = controllers.routes.UnauthorisedController.onPageLoad().url
  protected val journeyRecoveryUrl                                      = controllers.routes.JourneyRecoveryController.onPageLoad().url
  protected def clientJourney(utr: String): JourneyAnswers              = JourneyAnswers()
    .set(
      AgentSelectedClientPage,
      ClientList(utr = utr, companyRegNo = None, companyName = "Test Ltd", agentOwnRef = None)
    )
    .success
    .value
  protected def withUtr: UserAnswers                                    =
    UserAnswers("test-user-id", journeys = Map(journeyId -> clientJourney("1234567890")))
  protected def noUtr: UserAnswers                                      = UserAnswers("test-user-id", journeys = Map(journeyId -> JourneyAnswers()))
  protected def journeyUrl(url: String, id: String = journeyId): String =
    url + (if (url.contains("?")) "&" else "?") + "journeyId=" + id
  protected def ctActionsFor(
    isAgent: Boolean,
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound
  )(implicit ec: ExecutionContext): CTActions = {
    val sessionService   = mock[SessionManagementService]
    when(sessionService.get(any[String]())).thenReturn(Future.successful(answers))
    val hasClientService = mock[HasClientService]
    when(hasClientService.getHasClient(any())(any())).thenReturn(hasClient)
    new CTActions(
      new StubIdentifierAction(
        utr = if (isAgent) None else Some("1234567890"),
        irAgentReference = if (isAgent) Some("ABC123") else None
      ),
      new DataRetrievalActionImpl(sessionService),
      new DataRequiredActionImpl(),
      new AgentClientOrgAuthorisationGuard(hasClientService)
    )
  }
}
