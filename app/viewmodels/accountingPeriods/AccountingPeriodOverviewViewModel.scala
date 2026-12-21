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

package viewmodels.accountingPeriods

import models.AccountingPeriodOverview
import play.api.i18n.Messages
import play.api.mvc.Call
import uk.gov.hmrc.govukfrontend.views.Aliases.{TableRow, Text}
import views.ViewUtils.formatCurrency
import controllers.routes

import java.time.LocalDate

case class AccountingPeriodOverviewRow(
  description: String,
  amount: BigDecimal,
  isLink: Option[Boolean],
  href: Option[Call],
  classes: String = ""
) {
  val amountAsString: String = formatCurrency(amount)
}

case class AccountingPeriodOverviewViewModel(
  taxReference: Long,
  total: BigDecimal,
  accountingPeriodEndDate: LocalDate,
  rows: Seq[AccountingPeriodOverviewRow]
) {

  val taxReferenceAsString: String = taxReference.toString

  def totalRow(label: String): Seq[TableRow] =
    Seq(
      TableRow(content = Text(label), classes = "govuk-!-font-weight-bold"),
      TableRow(
        content = Text(formatCurrency(total)),
        classes = "govuk-!-font-weight-bold govuk-table__cell govuk-table__cell--numeric"
      )
    )

}

object AccountingPeriodOverviewViewModel {
  def toViewModel(
    accountingPeriodEndDate: LocalDate,
    accountingPeriodOverview: AccountingPeriodOverview,
    taxReference: Long
  )(implicit messages: Messages): AccountingPeriodOverviewViewModel = {
    val subTotal =
      accountingPeriodOverview.taxTotal + accountingPeriodOverview.interestTotal + accountingPeriodOverview.penaltyTotal
    AccountingPeriodOverviewViewModel(
      taxReference = taxReference,
      total =
        accountingPeriodOverview.taxTotal + accountingPeriodOverview.interestTotal + accountingPeriodOverview.penaltyTotal + accountingPeriodOverview.payslipTotal + accountingPeriodOverview.repayReallocTotal + accountingPeriodOverview.adjustmentTotal,
      accountingPeriodEndDate = accountingPeriodEndDate,
      rows = Seq(
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.taxes"),
          amount = accountingPeriodOverview.taxTotal,
          isLink = Some(
            isHyperlinkBasedOnDisplayFlagAndAmount(
              accountingPeriodOverview.taxTotal,
              accountingPeriodOverview.taxIsDisplayNeededFlag
            )
          ),
          href = Some(routes.TaxTransactionsController.onPageLoad())
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.interest"),
          amount = accountingPeriodOverview.interestTotal,
          isLink = Some(
            isHyperlinkBasedOnDisplayFlagAndAmount(
              accountingPeriodOverview.interestTotal,
              accountingPeriodOverview.interestIsDisplayNeededFlag
            )
          ),
          href = Some(routes.InterestController.onPageLoad())
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.penalties"),
          amount = accountingPeriodOverview.penaltyTotal,
          isLink = Some(isHyperLinkBasedOnValue(accountingPeriodOverview.penaltyTotal)),
          href = Some(routes.PenaltiesAccountingPeriodController.onPageLoad())
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.subtotal"),
          amount = subTotal,
          isLink = None,
          href = None,
          classes = "govuk-!-font-weight-bold"
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.payments"),
          amount = accountingPeriodOverview.payslipTotal,
          isLink = Some(
            isHyperlinkBasedOnDisplayFlagAndAmount(
              accountingPeriodOverview.payslipTotal,
              accountingPeriodOverview.paymentIsDisplayNeededFlag
            )
          ),
          href = Some(routes.PaymentsController.onPageLoad())
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.repayments"),
          amount = accountingPeriodOverview.repayReallocTotal,
          isLink = Some(
            isHyperlinkBasedOnDisplayFlagAndAmount(
              accountingPeriodOverview.repayReallocTotal,
              accountingPeriodOverview.repayReallocIsDisplayNeededFlag
            )
          ),
          href = Some(routes.RepaymentsReallocationsController.onPageLoad())
        ),
        AccountingPeriodOverviewRow(
          description = messages("accountingPeriodOverview.adjustments"),
          amount = accountingPeriodOverview.adjustmentTotal,
          isLink = Some(isHyperLinkBasedOnValue(accountingPeriodOverview.adjustmentTotal)),
          href = Some(routes.AdjustmentsAccountingPeriodController.onPageLoad())
        )
      )
    )
  }

  private def isHyperLinkBasedOnValue(amount: BigDecimal): Boolean =
    amount != BigDecimal(0.00)

  private def isHyperlinkBasedOnDisplayFlagAndAmount(amount: BigDecimal, displayFlag: Boolean): Boolean = {
    val valueNonZero = isHyperLinkBasedOnValue(amount)
    (valueNonZero, displayFlag) match {
      case (false, true)  => true
      case (false, false) => false
      case (true, _)      => true
    }
  }
}
