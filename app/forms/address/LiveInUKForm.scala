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

import play.api.data.Form
import play.api.data.Forms.*
import play.api.i18n.Messages

import javax.inject.Singleton

@Singleton
class LiveInUKForm {

  def form: Form[Boolean] = Form(
    single(
      "livesInUK" -> optional(boolean)
        .verifying("Please select yes if you live in the UK", _.isDefined)
        .transform[Boolean](_.get, Some(_))
    )
  )

}

object LiveInUKForm {
//  case class RankedSchemes(topRankedScheme: String)
}

