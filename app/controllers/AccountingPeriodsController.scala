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

import controllers.actions.CTActions
import controllers.Execution.trampoline
import javax.inject.Inject
import play.api.i18n.Lang.logger
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.AccountPositionService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.accountingPeriods.AccountingPeriodsViewModel
import views.html.AccountingPeriodsView

import scala.concurrent.Future

class AccountingPeriodsController @Inject() (
  override val messagesApi: MessagesApi,
  ctActions: CTActions,
  val controllerComponents: MessagesControllerComponents,
  view: AccountingPeriodsView,
  service: AccountPositionService
) extends FrontendBaseController
    with I18nSupport {

  def onPageLoad: Action[AnyContent] =
    ctActions.authorised.async { implicit request =>

      val maybeInputs = for {
        journeyId <- request.getQueryString("journeyId")
        _         <- request.userAnswers.journeyAnswers(journeyId)
        taxRef    <- request.utr.flatMap(_.toLongOption)
      } yield taxRef

      maybeInputs match {
        case Some(taxRef) =>
          service
            .getAccountPosition(taxRef)
            .map { response =>
              val viewModel = AccountingPeriodsViewModel.toViewModel(
                accountingPeriods = response,
                taxReference = taxRef
              )

              Ok(view(viewModel))
            }
            .recover { case ex =>
              logger.error(
                s"Unexpected failure while retrieving accounting periods: ${ex.getMessage}"
              )
              Redirect(routes.JourneyRecoveryController.onPageLoad())
            }

        case None =>
          logger.warn(
            s"Missing journey or valid UTR for userId:${request.userId}"
          )
          Future.successful(
            Redirect(routes.JourneyRecoveryController.onPageLoad())
          )
      }
    }
}
