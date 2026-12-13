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

import connectors.exchange.SelectedSchemes
import connectors.exchange.referencedata.Scheme
import forms.SelectedSchemesForm2.{SchemePreferences2, maxSchemes}
import models.page.SelectedSchemesPage
import play.api.data.Forms.*
import play.api.data.format.Formatter
import play.api.data.{Form, FormError}
import play.api.i18n.Messages

import scala.language.implicitConversions

class SelectedSchemesForm2(allSchemes: Seq[Scheme], isSdipFaststream: Boolean) {

  private val page = SelectedSchemesPage(allSchemes)

  // Sdip FS candidates are automatically given the Sdip scheme so they can have one more than the max in total
  // This is why we filter out the Sdip scheme below when performing the validation checks
  // Note Sdip FS is currently not supported, but we retain the code in case the business decides to reactivate it
  private val maxFaststreamSchemes = maxSchemes

  def form(implicit messages: Messages): Form[SchemePreferences2] = {
    Form(
      mapping(
        "schemes" -> of(schemeFormatter("schemes"))
      )(SchemePreferences2.apply)(f => Some(f.schemes)))
  }

  //scalastyle:off cyclomatic.complexity
  private def schemeFormatter(formKey: String)(implicit messages: Messages) = new Formatter[List[String]] {
    def bind(key: String, request: Map[String, String]): Either[Seq[FormError], List[String]] = {
      //scalastyle:off
      println("***")
      println("*** schemeFormatter called")
      println("***")
//      page.getSchemesByPriority(data) match {
      request.schemesParam match {
        case selectedSchemes if selectedSchemes.isEmpty || (isSdipFaststream && selectedSchemes.map(_.toLowerCase) == Seq("sdip")) =>
          Left(List(FormError(formKey, Messages("schemes.required"))))
        case selectedSchemes if isSdipFaststream && selectedSchemes.filterNot(_.toLowerCase == "sdip").size > maxFaststreamSchemes =>
          Left(List(FormError(formKey, Messages("schemes.tooMany", maxFaststreamSchemes))))
        case selectedSchemes if !isSdipFaststream && selectedSchemes.size > maxFaststreamSchemes =>
          Left(List(FormError(formKey, Messages("schemes.tooMany", maxFaststreamSchemes))))
        case selectedSchemes if selectedSchemes.size > allSchemes.size =>
          Left(List(FormError(formKey, Messages("schemes.required"))))
        case selectedSchemes if page.getInvalidSchemes(selectedSchemes).nonEmpty =>
          Left(List(FormError(formKey, Messages("schemes.required"))))
        case selectedSchemes if page.stemAndNonStemBothSelected(selectedSchemes) =>
          Left(List(FormError(formKey, Messages("schemes.stemAndNonStemBothSelected"))))
        case selectedSchemes =>
          Right(selectedSchemes)
      }
    }

    def unbind(key: String, value: List[String]): Map[String, String] = {
      val xx = value.zipWithIndex.foldLeft(Map.empty[String, String])(
        (res, pair) => res + (s"$key[${pair._2}]" -> pair._1))
      //scalastyle:off
      println("***")
      println(s"*** unbind xx=$xx")
      println("***")
      xx
    }
  } //scalastyle:on

  implicit class RequestValidation(data: Map[String, String]) {
//    def param(name: String): Option[String] = request.collectFirst { case (key, value) if key == name => value }

    val schemes = "schemes"

    def schemesParam: List[String] = {
      val xx = data.view.filterKeys(_.contains(schemes)).values.toList
      //scalastyle:off
      println("***")
      println(s"*** xx=$xx")
      println("***")
      xx
    }
  }
}

object SelectedSchemesForm2 {

  val maxSchemes = 3

//  case class SchemePreferences(schemes: List[String], orderAgreed: Boolean, eligible: Boolean)
  case class SchemePreferences2(schemes: List[String])
  case class SchemePreferencesExchange(schemes: List[String], orderAgreed: Boolean, eligible: Boolean)

  implicit def toSchemePreferences(selectedSchemes: SelectedSchemes): SchemePreferences2 = SchemePreferences2(
    selectedSchemes.schemes//,
//    selectedSchemes.orderAgreed,
//    selectedSchemes.eligible
  )

  implicit def toSelectedSchemes(schemePreferences: SchemePreferences2): SelectedSchemes = SelectedSchemes(
    schemePreferences.schemes, orderAgreed = true, eligible = true
//    schemePreferences.orderAgreed,
//    schemePreferences.eligible
  )
}
