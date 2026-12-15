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

package viewmodels

import controllers.routes
import controllers.gpa.routes.{GroupPaymentArrangementController, GroupTaxChargesController}
import uk.gov.hmrc.govukfrontend.views.viewmodels.breadcrumbs.{Breadcrumbs, BreadcrumbsItem}
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import play.api.i18n.Messages

object PageBreadcrumbs {

  def accountingPeriodOverviewPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      )
    )
  )

  def taxTransactionsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def penaltiesAccountingPeriodPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def adjustmentsTransactionsAccountingPeriodPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def interestPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def interestStillAccruingPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.interest")),
        href = Some(routes.InterestController.onPageLoad().url)
      )
    )
  )

  def paymentsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def debitInterestAccountingPeriodPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.interest")),
        href = Some(routes.InterestController.onPageLoad().url)
      )
    )
  )

  def repaymentInterestPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.interest")),
        href = Some(routes.InterestController.onPageLoad().url)
      )
    )
  )

  def creditInterestPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.interest")),
        href = Some(routes.InterestController.onPageLoad().url)
      )
    )
  )

  def repaymentsReallocationsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriods")),
        href = Some(routes.AccountingPeriodsController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.accountingPeriodEnding")),
        href = Some(routes.AccountingPeriodOverviewController.onPageLoad().url)
      )
    )
  )

  def accountingPeriodsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/"))
    )
  )

  def groupPaymentArrangementPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/"))
    )
  )

  def paymentAllocationDetailsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.gpa")),
        href = Some(GroupPaymentArrangementController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.groupTaxes")),
        href = Some(GroupTaxChargesController.onPageLoad(Some(1)).url)
      )
    )
  )

  def gpaDetailsGroupPaymentArrangementPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.groupPaymentArrangements")),
        href = Some(controllers.gpa.routes.GroupPaymentArrangementController.onPageLoad().url)
      )
    )
  )

  def groupTaxChargesPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.groupPaymentArrangements")),
        href = Some(controllers.gpa.routes.GroupPaymentArrangementController.onPageLoad().url)
      )
    )
  )

  /** Only payment pages use these cross-service breadcrumbs. */
  def withPaymentJourney(
    breadcrumbs: Breadcrumbs,
    request: play.api.mvc.RequestHeader,
    appConfig: config.FrontendAppConfig
  ): Breadcrumbs =
    request.getQueryString("journeyId").fold(breadcrumbs) { id =>
      val home = request match {
        case data: models.requests.DataRequest[?] if data.irAgentReference.isDefined =>
          appConfig.selectedHomeUrl(id)
        case _                                                                       => appConfig.organisationHomeUrl(id)
      }
      breadcrumbs.copy(items = breadcrumbs.items.map { item =>
        item.copy(href = item.href.map {
          case "/" => home
          case url => utils.JourneyUrl.withJourney(play.api.mvc.Call("GET", url), request).url
        })
      })
    }

  def findYourPaymentPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/"))
    )
  )

  def paymentResultsPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.findYourPayment")),
        href = Some(controllers.payments.routes.FindYourPaymentController.onPageLoad().url)
      )
    )
  )

  def paymentAllocationPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/")),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.findYourPayment")),
        href = Some(controllers.payments.routes.FindYourPaymentController.onPageLoad().url)
      ),
      BreadcrumbsItem(
        content = Text(messages("breadcrumbs.paymentResults")),
        href = Some(controllers.payments.routes.PaymentResultsController.onPageLoad().url)
      )
    )
  )

  def paymentsOnAccountPage(implicit messages: Messages): Breadcrumbs = Breadcrumbs(
    // TODO: Add hrefs
    items = Seq(
      BreadcrumbsItem(content = Text(messages("breadcrumbs.home")), href = Some("/"))
    )
  )

}
