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

import base.SpecBase
import config.FrontendAppConfig
import controllers.actions.TestAuthRetrievals.~
import controllers.routes
import models.agentValidation.ClientListDownloadStatusTransformed
import models.agentValidation.ClientListDownloadStatusTransformed.{Failed, InProgress, InitiateDownload, Succeeded}
import models.requests.IdentifierRequest
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.*
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import play.api.{Application, inject}
import services.agentValidation.ClientListDownloadStatusService
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.AffinityGroup.{Agent, Individual, Organisation}
import uk.gov.hmrc.auth.core.retrieve.~
import uk.gov.hmrc.http.HeaderCarrier

import java.util.UUID
import scala.concurrent.{ExecutionContext, Future}

class AuthenticatedIdentifierActionSpec extends SpecBase with MockitoSugar {
  implicit val ec: ExecutionContext                                                            = ExecutionContext.global
  private val active                                                                           = "activated"
  private val inactive                                                                         = "inactive"
  def enrolments(key: String, identifierKey: String, value: String, state: String): Enrolments =
    Enrolments(Set(Enrolment(key, Seq(EnrolmentIdentifier(identifierKey, value)), state)))
  private trait Fixture {
    val id: String = UUID.randomUUID().toString

    val mockAuthConnector: AuthConnector                   = mock[AuthConnector]
    val mockStatusService: ClientListDownloadStatusService = mock[ClientListDownloadStatusService]

    type RetrievalsType = Option[String] ~ Enrolments ~ Option[AffinityGroup] ~ Option[CredentialRole]

    val application: Application = applicationBuilder(userAnswers = None)
      .overrides(inject.bind[AuthConnector].toInstance(mockAuthConnector))
      .build()

    val bodyParsers: BodyParsers.Default = application.injector.instanceOf[BodyParsers.Default]
    val appConfig: FrontendAppConfig     = application.injector.instanceOf[FrontendAppConfig]

    var captured: Option[IdentifierRequest[?]] = None

    def givenAuth(e: Enrolments, affinity: AffinityGroup, role: CredentialRole): Unit =
      when(mockAuthConnector.authorise[RetrievalsType](any(), any())(any(), any()))
        .thenReturn(Future.successful(Some(id) ~ e ~ Some(affinity) ~ Some(role)))

    def givenDownloadStatus(status: ClientListDownloadStatusTransformed): Unit =
      when(mockStatusService.getClientListDownloadStatus(any[HeaderCarrier](), any[ExecutionContext]()))
        .thenReturn(Future.successful(status))

    def run(): Future[Result] = {
      val action                       = new AuthenticatedIdentifierAction(mockAuthConnector, mockStatusService, appConfig, bodyParsers)
      val request: Request[AnyContent] = FakeRequest()
      action.invokeBlock(
        request,
        (r: IdentifierRequest[AnyContent]) => {
          captured = Some(r)
          Future.successful(Results.Ok)
        }
      )
    }
  }

  private val unauthorised = routes.UnauthorisedController.onPageLoad().url
  private val recovery     = routes.JourneyRecoveryController.onPageLoad().url

  "AuthenticatedIdentifierAction" - {

    "an Organisation" - {

      "must be let in with an active IR-CT enrolment and a valid UTR" in new Fixture {
        givenAuth(enrolments("IR-CT", "UTR", "1234567890", active), Organisation, User)
        running(application) {
          val result = run()

          status(result) mustBe OK
          captured.value.utr mustBe Some("1234567890")
          captured.value.isAgent mustBe false
          captured.value.irAgentReference mustBe None
        }
      }

      Seq(
        "inactive enrolment"   -> enrolments("IR-CT", "UTR", "1234567890", inactive),
        "wrong enrolment key"  -> enrolments("IR-CT-AGENT", "UTR", "1234567890", active),
        "wrong identifier key" -> enrolments("IR-CT", "UTRNO", "1234567890", active),
        "malformed UTR"        -> enrolments("IR-CT", "UTR", "1234567", active),
        "no enrolments at all" -> Enrolments(Set.empty)
      ).foreach { case (name, e) =>
        s"must be redirected to unauthorised with $name" in new Fixture {
          givenAuth(e, Organisation, User)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(unauthorised)
          }
        }
      }

      "must be redirected to unauthorised as an Assistant" in new Fixture {
        givenAuth(enrolments("IR-CT", "UTR", "1234567890", active), Organisation, Assistant)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "an Agent" - {

      "must be let in, with isAgent set, when the client list download has succeeded" in new Fixture {
        givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active), Agent, User)
        givenDownloadStatus(Succeeded)
        running(application) {
          val result = run()

          status(result) mustBe OK
          captured.value.isAgent mustBe true
          captured.value.irAgentReference mustBe Some("N12A36")
          captured.value.utr mustBe None
        }
      }

      Seq[ClientListDownloadStatusTransformed](InProgress, Failed, InitiateDownload).foreach { downloadStatus =>
        s"must be redirected to unauthorised when the client list download is $downloadStatus" in new Fixture {
          givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active), Agent, User)
          givenDownloadStatus(downloadStatus)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(unauthorised)
            captured mustBe None
          }
        }
      }

      "must be redirected to journey recovery when the download status call fails" in new Fixture {
        givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active), Agent, User)
        when(mockStatusService.getClientListDownloadStatus(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.failed(new RuntimeException("boom")))
        running(application) {
          redirectLocation(run()) mustBe Some(recovery)
        }
      }

      Seq(
        "inactive enrolment"   -> enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", inactive),
        "wrong identifier key" -> enrolments("IR-CT-AGENT", "Agent", "N12A36", active),
        "malformed agent ref"  -> enrolments("IR-CT-AGENT", "IRAgentReference", "11241", active),
        "wrong enrolment key"  -> enrolments("IR", "IRAgentReference", "N12A36", active)
      ).foreach { case (name, e) =>
        s"must be redirected to unauthorised with $name" in new Fixture {
          givenAuth(e, Agent, User)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(unauthorised)
          }
        }
      }

      "must be redirected to unauthorised as an Assistant" in new Fixture {
        givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active), Agent, Assistant)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "an Individual" - {
      "must be redirected to unauthorised" in new Fixture {
        givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active), Individual, User)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }
  }
}
