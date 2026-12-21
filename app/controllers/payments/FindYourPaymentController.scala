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
import forms.payments.FindYourPaymentFormProvider
import models.payments.PaymentSearchCriteria
import pages.payments.PaymentSearchCriteriaPage
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.session.SessionManagementService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.payments.FindYourPaymentView
import utils.JourneyUrl
import forms.payments.FindYourPaymentFormData

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class FindYourPaymentController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  ctActions: CTActions,
  sessionRepository: SessionManagementService,
  view: FindYourPaymentView,
  findYourPaymentForm: FindYourPaymentFormProvider
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad: Action[AnyContent] =
    ctActions.authorised.async { implicit request =>
      request.getQueryString("journeyId") match {

        case Some(id) if request.userAnswers.journeyAnswers(id).isDefined =>
          val savedCriteria = request.userAnswers
            .journeyAnswers(id)
            .flatMap(_.get(PaymentSearchCriteriaPage))

          val preparedForm = savedCriteria match {
            case Some(criteria) =>
              findYourPaymentForm.form.fill(
                FindYourPaymentFormData(
                  amount = criteria.amount.toString,
                  startDate = criteria.fromDate,
                  endDate = criteria.toDate
                )
              )

            case None =>
              findYourPaymentForm.form
          }

          Future.successful(Ok(view(preparedForm)))

        case _ =>
          Future.successful(
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          )
      }
    }

  def onSubmit: Action[AnyContent] = ctActions.authorised.async { implicit request =>
    request.getQueryString("journeyId").filter(id => request.userAnswers.journeyAnswers(id).isDefined) match {
      case None            => Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
      case Some(journeyId) =>
        val boundForm  = findYourPaymentForm.form.bindFromRequest()
        val boundDates = findYourPaymentForm.datesForm.bindFromRequest()

        val formWithDateRangeError = boundDates.fold(
          _ => boundForm,
          {
            case (Some(start), Some(end)) if !end.isAfter(start) =>
              boundForm
                .withError("startDate", "findYourPayment.error.dateRange")
                .withError("endDate", "findYourPayment.error.dateRange")
            case _                                               => boundForm
          }
        )

        formWithDateRangeError.fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors))),
          formData => {
            val criteria = PaymentSearchCriteria(
              amount = BigDecimal(formData.amount),
              fromDate = formData.startDate,
              toDate = formData.endDate
            )

            sessionRepository
              .setJourneyAnswer(request.userAnswers.id, journeyId, PaymentSearchCriteriaPage, criteria)
              .map {
                case Some(_) => Redirect(JourneyUrl.withJourney(routes.PaymentResultsController.onPageLoad(), request))
                case None    => Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
              }
          }
        )
    }
  }

}
