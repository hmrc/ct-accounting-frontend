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

package forms.payments

import models.payments.PaymentSearchCriteria

import java.time.LocalDate

case class FindYourPaymentFormData(
  amount: String,
  startDate: Option[LocalDate],
  endDate: Option[LocalDate]
)

object FindYourPaymentFormData {

  def fromCriteria(criteria: PaymentSearchCriteria): FindYourPaymentFormData =
    FindYourPaymentFormData(
      amount = criteria.amount.setScale(2, BigDecimal.RoundingMode.HALF_UP).toString,
      startDate = criteria.fromDate,
      endDate = criteria.toDate
    )
}
