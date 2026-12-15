// 試験の見本（生成物の形に揃えて、手で書いたもの）。指示の型。
package io.github.robustive.sample;

/** 試験の見本: シーンの結果に添える指示（題材の ResponseDirective の形） */
public sealed interface ResponseDirective {

  /** 応答の状態の番号を変える */
  record responseWith(int statusCode) implements ResponseDirective {}
}
