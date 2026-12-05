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

package services.agentValidation

import connectors.agentValidation.HasClientConnector
import models.agentValidation.HasClient
import play.api.Logging
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.Future

class HasClientService @Inject() (
  connector: HasClientConnector
) extends Logging {

  def getHasClient(utr: Option[Long])(implicit
    hc: HeaderCarrier
  ): Future[HasClient] = {
    logger.info(
      s"Calling HasClientConnector" + connector
    )
    utr match {
      // case Some(value) => connector.hasClient(value)
      // todo when local testing is completed just get the prev from git repo and also its Spec unit test calss
      case Some(value) => Future.successful(HasClient(true))
      case None        =>
        Future.failed(new IllegalArgumentException(s"Invalid format provided for utr:$utr"))
    }

  }
}
