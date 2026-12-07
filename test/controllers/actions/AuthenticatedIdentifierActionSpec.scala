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
  implicit val ec: ExecutionContext = ExecutionContext.global

  private val active   = "activated"
  private val inactive = "inactive"

  def enrolments(key: String, identifierKey: String, value: String, state: String): Enrolments =
    Enrolments(Set(Enrolment(key, Seq(EnrolmentIdentifier(identifierKey, value)), state)))

  private val orgEnrolments   = enrolments("IR-CT", "UTR", "1234567890", active)
  private val agentEnrolments = enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", active)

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

    def givenAuth(
      e: Enrolments,
      affinity: AffinityGroup,
      role: CredentialRole,
      internalId: Option[String] = Some(id)
    ): Unit =
      when(mockAuthConnector.authorise[RetrievalsType](any(), any())(any(), any()))
        .thenReturn(Future.successful(internalId ~ e ~ Some(affinity) ~ Some(role)))

    def givenAuthFails(t: Throwable): Unit =
      when(mockAuthConnector.authorise[RetrievalsType](any(), any())(any(), any()))
        .thenReturn(Future.failed(t))

    def givenStatus(status: ClientListDownloadStatusTransformed): Unit =
      when(mockStatusService.getClientListDownloadStatus(any[HeaderCarrier](), any[ExecutionContext]()))
        .thenReturn(Future.successful(status))

    // the agent path always calls the status service, so default it to Succeeded
    givenStatus(Succeeded)

    private def runWith(action: IdentifierAction): Future[Result] = {
      val request: Request[AnyContent] = FakeRequest()
      action.invokeBlock(
        request,
        (r: IdentifierRequest[AnyContent]) => {
          captured = Some(r)
          Future.successful(Results.Ok)
        }
      )
    }

    def run(): Future[Result] =
      runWith(new AuthenticatedIdentifierAction(mockAuthConnector, mockStatusService, appConfig, bodyParsers))

    def runHome(): Future[Result] =
      runWith(new HomeIdentifierAction(mockAuthConnector, mockStatusService, appConfig, bodyParsers))
  }

  private val unauthorised = routes.UnauthorisedController.onPageLoad().url
  private val recovery     = routes.JourneyRecoveryController.onPageLoad().url
  private val home         = routes.IndexController.onPageLoad().url

  "AuthenticatedIdentifierAction" - {

    "an Organisation" - {

      "must be let in with an active IR-CT enrolment and a valid UTR" in new Fixture {
        givenAuth(orgEnrolments, Organisation, User)
        running(application) {
          val result = run()

          status(result) mustBe OK
          captured.value.userId mustBe id
          captured.value.utr mustBe Some("1234567890")
          captured.value.irAgentReference mustBe None
        }
      }

      "must not call the client list download status service" in new Fixture {
        givenAuth(orgEnrolments, Organisation, User)
        running(application) {
          status(run()) mustBe OK
          verifyNoInteractions(mockStatusService)
        }
      }

      "must not have a client list status on the request" in new Fixture {
        givenAuth(orgEnrolments, Organisation, User)
        running(application) {
          status(run()) mustBe OK
          captured.value.attrs.get(ClientListDownloadStatusTransformed.RequestKey) mustBe None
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
      Seq(
        "UTR with 9 digits"       -> "123456789",
        "UTR with 11 digits"      -> "12345678901",
        "UTR containing a letter" -> "123456789A",
        "UTR containing a space"  -> "12345 6789",
        "UTR containing a symbol" -> "123456789-"
      ).foreach { case (name, utr) =>
        s"must be redirected to unauthorised with $name" in new Fixture {
          givenAuth(enrolments("IR-CT", "UTR", utr, active), Organisation, User)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(unauthorised)
            captured mustBe None
          }
        }
      }

      "must be let in with a UTR of exactly 10 digits, including leading zeros" in new Fixture {
        givenAuth(enrolments("IR-CT", "UTR", "0123456789", active), Organisation, User)
        running(application) {
          status(run()) mustBe OK
          captured.value.utr mustBe Some("0123456789")
        }
      }
      "must be redirected to unauthorised as an Assistant" in new Fixture {
        givenAuth(orgEnrolments, Organisation, Assistant)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "an Agent" - {

      "must be let in when the client list download has succeeded" in new Fixture {
        givenAuth(agentEnrolments, Agent, User)
        running(application) {
          val result = run()

          status(result) mustBe OK
          captured.value.userId mustBe id
          captured.value.irAgentReference mustBe Some("N12A36")
          captured.value.utr mustBe None
        }
      }

      "must have the client list status on the request" in new Fixture {
        givenAuth(agentEnrolments, Agent, User)
        running(application) {
          status(run()) mustBe OK
          captured.value.attrs.get(ClientListDownloadStatusTransformed.RequestKey) mustBe Some(Succeeded)
        }
      }

      Seq(
        "in progress"       -> InProgress,
        "initiate download" -> InitiateDownload,
        "failed"            -> Failed
      ).foreach { case (name, downloadStatus) =>
        s"must be redirected home, without running the block, when the client list download is $name" in new Fixture {
          givenAuth(agentEnrolments, Agent, User)
          givenStatus(downloadStatus)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(home)
            captured mustBe None
          }
        }
      }
      Seq(
        "agent reference with 5 characters"  -> "N12A3",
        "agent reference with 7 characters"  -> "N12A367",
        "agent reference with a symbol"      -> "N12A3!",
        "agent reference with a space"       -> "N12 36",
        "agent reference with an underscore" -> "N12A_6"
      ).foreach { case (name, ref) =>
        s"must be redirected to unauthorised with $name" in new Fixture {
          givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", ref, active), Agent, User)
          running(application) {
            val result = run()

            status(result) mustBe SEE_OTHER
            redirectLocation(result) mustBe Some(unauthorised)
            captured mustBe None
            verifyNoInteractions(mockStatusService)
          }
        }
      }

      Seq(
        "upper case letters and digits" -> "N12A36",
        "lower case letters and digits" -> "n12a36",
        "mixed case letters"            -> "aBcDeF",
        "digits only"                   -> "123456"
      ).foreach { case (name, ref) =>
        s"must be let in with a valid agent reference of $name" in new Fixture {
          givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", ref, active), Agent, User)
          running(application) {
            status(run()) mustBe OK
            captured.value.irAgentReference mustBe Some(ref)
          }
        }
      }
      "must be redirected to journey recovery when the download status call fails" in new Fixture {
        givenAuth(agentEnrolments, Agent, User)
        when(mockStatusService.getClientListDownloadStatus(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.failed(new RuntimeException("boom")))
        running(application) {
          val result = run()

          redirectLocation(result) mustBe Some(recovery)
          captured mustBe None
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
            verifyNoInteractions(mockStatusService)
          }
        }
      }

      "must be redirected to unauthorised as an Assistant" in new Fixture {
        givenAuth(agentEnrolments, Agent, Assistant)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "an Individual" - {
      "must be redirected to unauthorised" in new Fixture {
        givenAuth(agentEnrolments, Individual, User)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "when there is no internal id" - {
      "must be redirected to unauthorised" in new Fixture {
        givenAuth(orgEnrolments, Organisation, User, internalId = None)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }

    "when auth fails" - {

      "must redirect to login when there is no active session" in new Fixture {
        givenAuthFails(new MissingBearerToken)
        running(application) {
          val result = run()

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value must startWith(appConfig.loginUrl)
        }
      }

      "must redirect to unauthorised on any other authorisation exception" in new Fixture {
        givenAuthFails(new InsufficientEnrolments)
        running(application) {
          redirectLocation(run()) mustBe Some(unauthorised)
        }
      }
    }
  }

  "HomeIdentifierAction" - {

    "must let an organisation in without calling the status service" in new Fixture {
      givenAuth(orgEnrolments, Organisation, User)
      running(application) {
        status(runHome()) mustBe OK
        captured.value.utr mustBe Some("1234567890")
        verifyNoInteractions(mockStatusService)
      }
    }

    Seq(
      "succeeded"         -> Succeeded,
      "in progress"       -> InProgress,
      "initiate download" -> InitiateDownload,
      "failed"            -> Failed
    ).foreach { case (name, downloadStatus) =>
      s"must let an agent in with the status on the request when the download is $name" in new Fixture {
        givenAuth(agentEnrolments, Agent, User)
        givenStatus(downloadStatus)
        running(application) {
          status(runHome()) mustBe OK
          captured.value.irAgentReference mustBe Some("N12A36")
          captured.value.attrs.get(ClientListDownloadStatusTransformed.RequestKey) mustBe Some(downloadStatus)
        }
      }
    }

    "must still redirect an agent to unauthorised with an invalid enrolment" in new Fixture {
      givenAuth(enrolments("IR-CT-AGENT", "IRAgentReference", "N12A36", inactive), Agent, User)
      running(application) {
        redirectLocation(runHome()) mustBe Some(unauthorised)
      }
    }
  }
}
