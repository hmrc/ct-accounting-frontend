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

import controllers.Execution.trampoline
import controllers.actions.CTActions
import utils.JourneyUrl
import play.api.i18n.Lang.logger
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.payments.PaymentsOnAccountService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.payments.PaymentsOnAccountViewModel
import views.html.payments.PaymentsOnAccountView

import javax.inject.Inject
import scala.concurrent.Future

class PaymentsOnAccountController @Inject() (
  override val messagesApi: MessagesApi,
  ctActions: CTActions,
  val controllerComponents: MessagesControllerComponents,
  view: PaymentsOnAccountView,
  service: PaymentsOnAccountService
) extends FrontendBaseController
    with I18nSupport {

  def onPageLoad(page: Option[Int]): Action[AnyContent] =
    ctActions.authorised.async { implicit request =>

      val maybeTaxRef = for {
        journeyId <- request.getQueryString("journeyId")
        _         <- request.userAnswers.journeyAnswers(journeyId)
        taxRef    <- request.utr.flatMap(_.toLongOption)
      } yield taxRef

      maybeTaxRef match {
        case Some(taxRef) =>
          service
            .getPaymentsOnAccount(taxRef)
            .map { response =>
              val viewModel = PaymentsOnAccountViewModel.toViewModel(
                response,
                page,
                pageUrl = pageNumber =>
                  JourneyUrl
                    .withJourney(
                      routes.PaymentsOnAccountController.onPageLoad(Some(pageNumber)),
                      request
                    )
                    .url
              )

              Ok(view(viewModel))
            }
            .recover { case ex =>
              logger.error(
                s"Unexpected failure while retrieving payments on account: ${ex.getMessage}"
              )
              Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
            }

        case None =>
          logger.warn(
            s"Missing journey or valid UTR for userId:${request.userId}"
          )
          Future.successful(
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          )
      }
    }
}
