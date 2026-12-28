package io.github.testotter.lang.java;

import com.github.javaparser.ast.body.MethodDeclaration;

/**
 * A clause method and the class it comes from (LLD §10.6).
 *
 * @param text the class
 * @param method the method
 */
record ClauseMethod(ClassText text, MethodDeclaration method) {}
