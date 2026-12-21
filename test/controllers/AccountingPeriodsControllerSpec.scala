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

package controllers

import base.{CTActionsBase, SpecBase}
import connectors.AccountPositionConnector
import helpers.AccountPositionHelper
import models.UserAnswers
import models.agentValidation.HasClient
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.AccountPositionService
import uk.gov.hmrc.http.HeaderCarrier
import viewmodels.accountingPeriods.AccountingPeriodsViewModel
import views.html.AccountingPeriodsView

import scala.concurrent.{ExecutionContext, Future}

class AccountingPeriodsControllerSpec extends SpecBase with CTActionsBase with AccountPositionHelper {

  implicit val ec: ExecutionContext = ExecutionContext.global

  private val taxRef = 1234567890L

  private def application(connector: AccountPositionConnector) =
    applicationBuilder()
      .overrides(
        bind[AccountPositionConnector].toInstance(connector)
      )
      .build()

  private def controller(
    app: play.api.Application,
    answers: Option[UserAnswers] = Some(withUtr),
    hasClient: Future[HasClient] = clientFound
  ) = new AccountingPeriodsController(
    app.injector.instanceOf[MessagesApi],
    ctActionsFor(true, answers, hasClient),
    app.injector.instanceOf[MessagesControllerComponents],
    app.injector.instanceOf[AccountingPeriodsView],
    app.injector.instanceOf[AccountPositionService]
  )

  private def request(id: String = journeyId) =
    FakeRequest(
      GET,
      s"${routes.AccountingPeriodsController.onPageLoad().url}?journeyId=$id"
    )

  private def connectorReturning() = {
    val connector = mock[AccountPositionConnector]

    when(connector.getAccountPosition(any[Long]())(any[HeaderCarrier]()))
      .thenReturn(Future.successful(accountPositionResponse))

    connector
  }

  "AccountingPeriodsController" - {

    "must return OK and the correct view for a GET" in {
      val connector = connectorReturning()
      val app       = application(connector)

      running(app) {
        implicit val msgs: Messages = messages(app)

        val req    = request()
        val result = controller(app).onPageLoad(req)

        val view = app.injector.instanceOf[AccountingPeriodsView]

        val expectedViewModel = AccountingPeriodsViewModel.toViewModel(
          accountingPeriods = accountPositionResponse,
          taxReference = taxRef
        )

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(expectedViewModel)(req, msgs).toString

        verify(connector)
          .getAccountPosition(eqTo(taxRef))(any[HeaderCarrier]())
      }
    }

    "must preserve the journey ID in accounting period links" in {
      val connector = connectorReturning()
      val app       = application(connector)

      running(app) {
        val result = controller(app).onPageLoad(request())

        status(result) mustEqual OK

        val doc   = org.jsoup.Jsoup.parse(contentAsString(result))
        val links = doc.select("tbody.govuk-table__body a[href]")

        links.isEmpty mustBe false

        (0 until links.size()).foreach { index =>
          links.get(index).attr("href") must include(
            s"journeyId=$journeyId"
          )
        }
      }
    }

    "must redirect when exception from BE occurs" in {
      val connector = mock[AccountPositionConnector]

      when(connector.getAccountPosition(any[Long]())(any[HeaderCarrier]()))
        .thenReturn(Future.failed(new RuntimeException("Error")))

      val app = application(connector)

      running(app) {
        val result = controller(app).onPageLoad(request())

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl

        verify(connector)
          .getAccountPosition(eqTo(taxRef))(any[HeaderCarrier]())
      }
    }

    "must recover when the session is missing" in {
      val connector = connectorReturning()
      val app       = application(connector)

      running(app) {
        val result =
          controller(app, answers = None).onPageLoad(request())

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual journeyRecoveryUrl

        verify(connector, never())
          .getAccountPosition(any[Long]())(any[HeaderCarrier]())
      }
    }

    "must reject an unknown agent journey" in {
      val connector = connectorReturning()
      val app       = application(connector)

      running(app) {
        val result =
          controller(app).onPageLoad(request("unknown"))

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual unauthorisedUrl

        verify(connector, never())
          .getAccountPosition(any[Long]())(any[HeaderCarrier]())
      }
    }

    "must reject an unauthorised client" in {
      val connector = connectorReturning()
      val app       = application(connector)

      running(app) {
        val result = controller(
          app,
          hasClient = clientNotFound
        ).onPageLoad(request())

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual unauthorisedUrl

        verify(connector, never())
          .getAccountPosition(any[Long]())(any[HeaderCarrier]())
      }
    }

    "must use the selected client from the requested tab" in {
      val connector   = connectorReturning()
      val app         = application(connector)
      val otherTaxRef = 9876543210L

      val otherJourney =
        sessionWithClient(userAnswersId, otherTaxRef.toString)
          .journeys("tab-1")

      val answers = withUtr.copy(
        journeys = withUtr.journeys +
          ("tab-2" -> otherJourney)
      )

      running(app) {
        val result = controller(
          app,
          answers = Some(answers)
        ).onPageLoad(request("tab-2"))

        status(result) mustEqual OK

        verify(connector)
          .getAccountPosition(eqTo(otherTaxRef))(any[HeaderCarrier]())
      }
    }
    "must redirect to journey recovery when the selected client UTR is invalid" in {
      val connector = connectorReturning()
      val app       = application(connector)

      val answers = sessionWithClient(
        userAnswersId,
        "invalid-utr"
      )

      running(app) {
        val result = controller(
          app,
          answers = Some(answers)
        ).onPageLoad(request())

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual journeyRecoveryUrl

        verify(connector, never())
          .getAccountPosition(any[Long]())(any[HeaderCarrier]())
      }
    }
  }
}
