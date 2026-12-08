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
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.payments.FindYourPaymentView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class FindYourPaymentController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  ctActions: CTActions,
  sessionRepository: SessionRepository,
  view: FindYourPaymentView,
  findYourPaymentForm: FindYourPaymentFormProvider
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad: Action[AnyContent] = ctActions.authorised { implicit request =>
    Ok(view(findYourPaymentForm.form))
  }

  def onSubmit: Action[AnyContent] = ctActions.authorised.async { implicit request =>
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

        for {
          answers <- Future.fromTry(request.userAnswers.set(PaymentSearchCriteriaPage, criteria))
          _       <- sessionRepository.set(answers)
        } yield Redirect(controllers.payments.routes.PaymentResultsController.onPageLoad())
      }
    )
  }

}
