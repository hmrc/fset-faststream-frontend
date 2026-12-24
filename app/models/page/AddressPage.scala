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

package models.page

import play.twirl.api.{Html, HtmlFormat}

case class AddressPage(address: String) {
  def htmlFormattedAddress: Html = {
    // Escape the raw string so user input cannot inject malicious HTML
    val escaped = HtmlFormat.escape(address).body
    // Replace CRLF (\r\n), LF (\n), or literal "/r/n" with <br>
    val withBreaks = escaped.replaceAll("(\\r\\n|\\n|/r/n)", "<br>")
    // Wrap back in Html so Twirl renders the <br> tags
    Html(withBreaks)
  }
}
