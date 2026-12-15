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

package services

import javax.inject.{Inject, Singleton}

object SchemeRankingService {

  def moveUp(schemes: List[String], element: String): List[String] = schemes match {
    // 2-element list: move position 2 to position 1
    case List(first, second) if second == element => List(second, first)

    // 3-element list: move position 2 to position 1
    case List(first, second, third) if second == element => List(second, first, third)

    // 3-element list: move position 3 to position 2
    case List(first, second, third) if third == element => List(first, third, second)

    // Unchanged for all other lists
    case _ => schemes
  }

  def moveDown(schemes: List[String], element: String): List[String] = schemes match {
    // 2-element list: move position 1 to position 2
    case List(first, second) if first == element => List(second, first)

    // 3-element list: move position 1 to position 2
    case List(first, second, third) if first == element => List(second, first, third)

    // 3-element list: move position 2 to position 3
    case List(first, second, third) if second == element => List(first, third, second)

    // Unchanged for all other lists
    case _ => schemes
  }
}
