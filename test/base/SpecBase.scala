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

import config.FrontendAppConfig
import connectors.gpa.{CompanyNominatorConnector, GroupPaymentPeriodInRangeConnector}
import controllers.actions.*
import models.UserAnswers
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.{OptionValues, TryValues}
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.Application
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.test.FakeRequest

trait SpecBase
    extends AnyFreeSpec
    with Matchers
    with TryValues
    with OptionValues
    with ScalaFutures
    with IntegrationPatience {

  val userAnswersId: String = "id"

  def emptyUserAnswers: UserAnswers = UserAnswers(userAnswersId)

  def sessionWithClient(id: String, utr: String): UserAnswers =
    UserAnswers(
      id,
      journeys = Map(
        "tab-1" -> models.session.JourneyAnswers(
          play.api.libs.json.Json.obj(
            "AgentSelectedClient" -> play.api.libs.json.Json.toJson(
              models.manageClient.ClientList(utr, None, "Test client", None)
            )
          )
        )
      )
    )

  def messages(app: Application): Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  lazy val mockCompanyNominatorConnector: CompanyNominatorConnector                   = mock[CompanyNominatorConnector]
  lazy val mockGroupPaymentPeriodInRangeConnector: GroupPaymentPeriodInRangeConnector =
    mock[GroupPaymentPeriodInRangeConnector]
  lazy val mockFrontendAppConfig: FrontendAppConfig                                   =
    mock[FrontendAppConfig]

  protected def applicationBuilder(
    userAnswers: Option[UserAnswers] = None,
    identifier: Class[? <: IdentifierAction] = classOf[FakeIdentifierAction]
  ): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[IdentifierAction].to(identifier),
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers))
      )
}
