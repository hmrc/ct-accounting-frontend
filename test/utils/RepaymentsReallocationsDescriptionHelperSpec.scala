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

package utils

import base.SpecBase
import helpers.RepaymentsReallocationsHelper
import play.api.i18n.{Lang, Messages, MessagesApi, MessagesImpl}

class RepaymentsReallocationsDescriptionHelperSpec extends SpecBase with RepaymentsReallocationsHelper {

  val application = applicationBuilder().build()

  implicit val messagesApi: MessagesApi = application.injector.instanceOf[MessagesApi]
  implicit val messages: Messages       = MessagesImpl(Lang.defaultLang, messagesApi)

  "getDescription" - {

    "when repayReallocationDetails.type is B" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("B"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Repayment by BACS payment"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is C" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("C"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Card repayment"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is CRT" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("CRT"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Cancelled repayment"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is MiscTFR" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("MiscTFR"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Miscellaneous transfer"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is P" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("P"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Repayment by payable order"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is RFR" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("RFR"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Reallocation from AP ending 20 Dec 2003"

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is RTO" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("RTO"))

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Reallocation to AP ending 20 Dec 2003"

      result mustBe expectedResult
    }

    // AP End Date for Reallocation To is optional in db
    "when repayReallocationDetails.type is RTO and there's no ap end date" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("RTO"), accountingPeriodEndDate = None)

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Reallocation to AP ending "

      result mustBe expectedResult
    }

    "when repayReallocationDetails.type is RFR and there's no ap end date" in {
      val repayReallocType = reallocationsSummaryDetails.copy(`type` = Some("RFR"), accountingPeriodEndDate = None)

      val result: String = messages(RepaymentsReallocationsDescriptionHelper.getDescription(repayReallocType))

      val expectedResult = "Reallocation from AP ending "

      result mustBe expectedResult
    }
  }
}
