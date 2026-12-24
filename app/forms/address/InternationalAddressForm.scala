/*
 * Copyright 2023 HM Revenue & Customs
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

package forms.address

import forms.address.InternationalAddressForm.InternationalAddress
import play.api.data.Form
import play.api.data.Forms.*

import javax.inject.Singleton

@Singleton
class InternationalAddressForm {

  val form: Form[InternationalAddress] = Form(
    mapping(
      "address" -> text
        .verifying("Address is required", _.trim.nonEmpty)
        .verifying("Address must be 200 characters or fewer", _.length <= 200),
      "country" -> text
        .verifying("Country is required", _.trim.nonEmpty)
        .verifying("Country must be 100 characters or fewer", _.length <= 100)
    )(InternationalAddress.apply)(f => Some(Tuple.fromProductTyped(f)))
  )
}

object InternationalAddressForm {
  case class InternationalAddress(address: String, country: String)
}
