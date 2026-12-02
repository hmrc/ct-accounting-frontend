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

package viewmodels.payments

import controllers.payments.routes
import helpers.payments.PaymentsOnAccountResponseHelper
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.i18n.Messages
import play.api.test.Helpers.stubMessages
import utils.PaymentsDescriptionHelper

class PaymentsOnAccountViewModelSpec extends AnyWordSpec with Matchers with PaymentsOnAccountResponseHelper {

  implicit val messages: Messages = stubMessages()

  "PaymentsOnAccount.toViewModel" should {

    "check Payments On Account from the response, based on an empty list" in {
      val viewModel = PaymentsOnAccountViewModel.toViewModel(
        paymentsOnAccountEmptyList,
        Some(0),
        pageUrl = pageNumber => routes.PaymentsOnAccountController.onPageLoad(Some(0)).url
      )

      viewModel.paymentsOnAccountRows mustBe List.empty
    }

    "check Payments On Account from the response, based on a list with single item" in {
      val viewModel = PaymentsOnAccountViewModel.toViewModel(
        paymentsOnAccountSingleList,
        Some(0),
        pageUrl = pageNumber => routes.PaymentsOnAccountController.onPageLoad(Some(0)).url
      )

      viewModel.paymentsOnAccountRows mustBe Seq(
        PaymentsOnAccountRow(
          paymentDate = paymentsOnAccountSingleList.paymentsOnAccount(0).effectiveDateOfPayment,
          paymentAllocationDate = paymentsOnAccountSingleList.paymentsOnAccount(0).apEndDate,
          description = PaymentsDescriptionHelper.getPaymentsDescription(
            paymentsOnAccountSingleList.paymentsOnAccount(0).paymentType
          ),
          amount = paymentsOnAccountSingleList.paymentsOnAccount(0).postingAmount
        )
      )
    }

    "check Payments On Account from the response, based on a list with multiple items" in {
      val viewModel = PaymentsOnAccountViewModel.toViewModel(
        paymentsOnAccountMultipleList,
        Some(0),
        pageUrl = pageNumber => routes.PaymentsOnAccountController.onPageLoad(Some(0)).url
      )

      viewModel.paymentsOnAccountRows mustBe
        paymentsOnAccountMultipleList.paymentsOnAccount.map { row =>
          PaymentsOnAccountRow(
            paymentDate = row.effectiveDateOfPayment,
            paymentAllocationDate = row.apEndDate,
            description = PaymentsDescriptionHelper.getPaymentsDescription(row.paymentType),
            amount = row.postingAmount
          )
        }
    }
  }
}
