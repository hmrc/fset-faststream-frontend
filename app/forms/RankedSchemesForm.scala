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

package forms

import forms.RankedSchemesForm.RankedSchemes
import play.api.data.Form
import play.api.data.Forms.*
import play.api.i18n.Messages

import scala.language.implicitConversions

class RankedSchemesForm(allSchemes: Set[String]) {

  private val isValidScheme: String => Boolean = {
    scheme =>
      val result = allSchemes.contains(scheme)
      //scalastyle:off
      println("***")
      println(s"*** isValidScheme - result=$result, scheme=$scheme, allSchemes=$allSchemes")
      println("***")
      result
  }

  def form(implicit messages: Messages): Form[RankedSchemes] = {
    Form(
      mapping(
        // The field must contain a string and the string must be one of the values in the allSchemes set
        "topRankedScheme" -> nonEmptyText.verifying(
          "Invalid scheme selected",
          isValidScheme
        )
      )(RankedSchemes.apply)(f => Some(f.topRankedScheme)))
  }

}

object RankedSchemesForm {
  case class RankedSchemes(topRankedScheme: String)
}
