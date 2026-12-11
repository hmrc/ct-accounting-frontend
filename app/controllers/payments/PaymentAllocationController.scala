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

import controllers.actions.CTActions
import utils.JourneyUrl
import viewmodels.payments.PaymentAllocationViewModel
import pages.payments.PaymentSearchCriteriaPage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.payments.PaymentAllocationService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.payments.PaymentAllocationView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PaymentAllocationController @Inject() (
  override val messagesApi: MessagesApi,
  ctActions: CTActions,
  val controllerComponents: MessagesControllerComponents,
  paymentAllocationService: PaymentAllocationService,
  view: PaymentAllocationView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(page: Option[Int]): Action[AnyContent] = ctActions.authorised.async { implicit request =>
    val maybeInputs = for {
      taxRef    <- request.utr.flatMap(_.toLongOption)
      journeyId <- request.getQueryString("journeyId")
      journey   <- request.userAnswers.journeyAnswers(journeyId)
      criteria  <- journey.get(PaymentSearchCriteriaPage)
    } yield (taxRef, criteria)

    maybeInputs match {
      case None =>
        logger.warn(s"Missing UTR or payment search criteria for userId:${request.userId}")
        Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))

      case Some((taxRef, criteria)) =>
        paymentAllocationService
          .getPaymentType(taxRef, criteria.fromDate, criteria.toDate, criteria.amount)
          .map { paymentAllocation =>
            logger.info("Successfully retrieved payment type for payment allocation")
            val vm = PaymentAllocationViewModel.convertToViewModel(
              paymentAllocation,
              pageUrl = pageNumber =>
                JourneyUrl.withJourney(routes.PaymentAllocationController.onPageLoad(Some(pageNumber)), request).url,
              page
            )
            Ok(view(vm))
          }
          .recover { case ex =>
            logger.error(s"Unexpected failure: ${ex.getMessage}")
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }
  }
}
