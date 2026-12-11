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
import play.api.Logging
import play.api.mvc.Results.Redirect
import play.api.mvc.{ActionFilter, Result}
import pages.manageClient.AgentSelectedClientPage
import services.agentValidation.HasClientService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class AgentClientOrgAuthorisationGuard @Inject() (
  hasClientService: HasClientService
)(implicit val executionContext: ExecutionContext)
    extends ActionFilter[DataRequest]
    with Logging {

  def filter[A](request: DataRequest[A]): Future[Option[Result]] =
    if (request.irAgentReference.isEmpty) {
      Future.successful(None) // org: UTR came from login, already authorised by the identifier
    } else {
      implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)

      request
        .getQueryString("journeyId")
        .flatMap(request.userAnswers.journeyAnswers)
        .flatMap(_.get(AgentSelectedClientPage))
        .map(_.utr) match {
        case Some(utr) =>
          hasClientService
            .getHasClient(utr.toLongOption)
            .map[Option[Result]] { value =>
              if (value.status) {
                logger.info(s"Agent - Client validation Successful")
                None
              } else {
                logger.warn(s"Validation failure for userId:${request.userId}")
                Some(Redirect(controllers.routes.UnauthorisedController.onPageLoad()))
              }
            }
            .recover { case e =>
              logger.error(s"Error response from upstream: $e")
              Some(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
            }
        case None      =>
          logger.warn(s"UTR not supplied for userId =${request.userId}")
          Future.successful(Some(Redirect(controllers.routes.UnauthorisedController.onPageLoad())))
      }
    }
}
