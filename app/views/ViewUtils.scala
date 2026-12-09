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

package views

import play.api.data.Form
import play.api.i18n.{Lang, Messages}
import utils.DateTimeFormats

import java.time.LocalDate

object ViewUtils {

  def title(form: Form[_], title: String, section: Option[String] = None)(implicit messages: Messages): String =
    titleNoForm(
      title = s"${errorPrefix(form)} ${messages(title)}",
      section = section
    )

  def titleNoForm(title: String, section: Option[String] = None)(implicit messages: Messages): String =
    s"${messages(title)} - ${section.fold("")(messages(_) + " - ")}${messages("site.govuk")}"

  def errorPrefix(form: Form[_])(implicit messages: Messages): String =
    if (form.hasErrors || form.hasGlobalErrors) messages("error.title.prefix") else ""

  def formatDate(date: LocalDate, lang: Lang): String =
    date.format(DateTimeFormats.dateTimeFormat()(lang))

  def formatOptionalDate(date: Option[LocalDate], lang: Lang): String =
    date.map(_.format(DateTimeFormats.dateTimeFormat()(lang))).getOrElse("")

  def formatCurrency(amount: BigDecimal): String = {
    val formatter = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.UK)
    if (amount.signum < 0) s"-${formatter.format(amount.abs)}" else formatter.format(amount)
  }

  def formatPercentage(value: BigDecimal): String = {
    val valueAsDecimal = value / 100
    val formatter      = java.text.NumberFormat.getPercentInstance(java.util.Locale.UK)
    formatter.setMinimumFractionDigits(2)
    formatter.format(valueAsDecimal)
  }

}
