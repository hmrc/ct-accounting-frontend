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

package connectors.payments

import base.SpecBase
import com.github.tomakehurst.wiremock.client.WireMock.*
import helpers.payments.PaymentsOnAccountResponseHelper
import play.api.Configuration
import play.api.libs.json.Json
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.http.test.{HttpClientV2Support, WireMockSupport}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import scala.concurrent.ExecutionContext

class PaymentsOnAccountControllerSpec
    extends SpecBase
    with WireMockSupport
    with HttpClientV2Support
    with PaymentsOnAccountResponseHelper {

  implicit val ec: ExecutionContext = ExecutionContext.global
  implicit val hc: HeaderCarrier    = HeaderCarrier()

  private val taxRef = 1234567890L
  private val path   = s"/corporation-tax/payments-on-account/$taxRef"

  private lazy val servicesConfig = new ServicesConfig(
    Configuration(
      "microservice.services.corporation-tax.protocol" -> "http",
      "microservice.services.corporation-tax.host"     -> wireMockHost,
      "microservice.services.corporation-tax.port"     -> wireMockPort
    )
  )

  private lazy val connector = new PaymentsOnAccountConnector(httpClientV2, servicesConfig)

  "PaymentsOnAccountConnector.getPaymentsOnAccount" - {

    "must call the corporation-tax payments-on-account endpoint with the tax reference" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(ok(Json.toJson(paymentsOnAccountSingleList).toString))
      )

      connector.getPaymentsOnAccount(taxRef).futureValue

      wireMockServer.verify(1, getRequestedFor(urlEqualTo(path)))
    }

    "must return the parsed response when the API returns valid JSON" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(ok(Json.toJson(paymentsOnAccountSingleList).toString))
      )

      connector.getPaymentsOnAccount(taxRef).futureValue mustBe paymentsOnAccountSingleList
    }

    "must fail with a RuntimeException when the body is valid JSON of the wrong shape" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(ok("""{"unexpected":"shape"}"""))
      )

      val error = connector.getPaymentsOnAccount(taxRef).failed.futureValue

      error mustBe a[RuntimeException]
    }

    "must fail with a RuntimeException when the body is not JSON" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(ok("not json"))
      )

      val error = connector.getPaymentsOnAccount(taxRef).failed.futureValue

      error mustBe a[RuntimeException]
    }

    "must fail with a RuntimeException when the API returns a 500 with no body" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(serverError())
      )

      val error = connector.getPaymentsOnAccount(taxRef).failed.futureValue

      error mustBe a[RuntimeException]
    }

    "must fail with a RuntimeException when the API returns a 404 with no body" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(notFound())
      )

      val error = connector.getPaymentsOnAccount(taxRef).failed.futureValue

      error mustBe a[RuntimeException]
    }

    "must fail with a RuntimeException when the connection is reset" in {
      wireMockServer.stubFor(
        get(urlEqualTo(path))
          .willReturn(aResponse().withFault(com.github.tomakehurst.wiremock.http.Fault.CONNECTION_RESET_BY_PEER))
      )

      val error = connector.getPaymentsOnAccount(taxRef).failed.futureValue

      error mustBe a[RuntimeException]
    }
  }
}
