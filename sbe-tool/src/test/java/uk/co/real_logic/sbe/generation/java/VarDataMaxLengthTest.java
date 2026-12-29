/*
 * Copyright 2026 Real Logic Limited.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package uk.co.real_logic.sbe.generation.java;

import org.agrona.DirectBuffer;
import org.agrona.MutableDirectBuffer;
import org.agrona.concurrent.UnsafeBuffer;
import org.agrona.generation.CompilerUtil;
import org.agrona.generation.StringWriterOutputManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import uk.co.real_logic.sbe.Tests;
import uk.co.real_logic.sbe.ir.Ir;
import uk.co.real_logic.sbe.xml.IrGenerator;
import uk.co.real_logic.sbe.xml.ParserOptions;

import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static uk.co.real_logic.sbe.xml.XmlSchemaParser.parse;

class VarDataMaxLengthTest
{
    private static final int BLOCK_LENGTH = 4;

    private final UnsafeBuffer buffer = new UnsafeBuffer(new byte[512]);
    private Map<String, CharSequence> sources;
    private String packageName;

    @BeforeEach
    void setUp() throws Exception
    {
        final Ir ir;
        try (InputStream in = Tests.getLocalResource("var-data-max-length-schema.xml"))
        {
            ir = new IrGenerator().generate(parse(in, ParserOptions.builder().stopOnError(true).build()));
        }

        final StringWriterOutputManager outputManager = new StringWriterOutputManager();
        packageName = ir.applicableNamespace();
        outputManager.setPackageName(packageName);
        new JavaGenerator(
            ir, MutableDirectBuffer.class.getName(), DirectBuffer.class.getName(), true, false, false, outputManager)
            .generate();
        sources = outputManager.getSources();
    }

    @ParameterizedTest
    @CsvSource({ "DefaultMax,254", "SchemaMax,10" })
    void shouldReadVarDataAtMaxLength(final String message, final int maxLength) throws Exception
    {
        final Class<?> clazz = compileDecoder(message);

        final Object skipped = wrap(clazz, maxLength);
        assertEquals(maxLength, clazz.getMethod("skipPayload").invoke(skipped));

        final Object string = wrap(clazz, maxLength);
        assertEquals(maxLength, ((String)clazz.getMethod("payload").invoke(string)).length());

        final StringBuilder appendable = new StringBuilder();
        assertEquals(
            maxLength, clazz.getMethod("getPayload", Appendable.class).invoke(wrap(clazz, maxLength), appendable));
        assertEquals(maxLength, appendable.length());

        final UnsafeBuffer wrapped = new UnsafeBuffer();
        clazz.getMethod("wrapPayload", DirectBuffer.class).invoke(wrap(clazz, maxLength), wrapped);
        assertEquals(maxLength, wrapped.capacity());

        assertEquals(maxLength, clazz.getMethod("getPayload", byte[].class, int.class, int.class)
            .invoke(wrap(clazz, maxLength), new byte[maxLength], 0, maxLength));
        assertEquals(maxLength, clazz.getMethod("getPayload", MutableDirectBuffer.class, int.class, int.class)
            .invoke(wrap(clazz, maxLength), new UnsafeBuffer(new byte[maxLength]), 0, maxLength));
    }

    @ParameterizedTest
    @CsvSource({ "DefaultMax,255", "SchemaMax,11" })
    void shouldRejectVarDataAboveMaxLength(final String message, final int length) throws Exception
    {
        final Class<?> clazz = compileDecoder(message);

        assertRejected(clazz, length, clazz.getMethod("skipPayload"));
        assertRejected(clazz, length, clazz.getMethod("payload"));
        assertRejected(clazz, length, clazz.getMethod("getPayload", Appendable.class), new StringBuilder());
        assertRejected(clazz, length, clazz.getMethod("wrapPayload", DirectBuffer.class), new UnsafeBuffer());
        assertRejected(clazz, length,
            clazz.getMethod("getPayload", byte[].class, int.class, int.class), new byte[length], 0, length);
        assertRejected(clazz, length,
            clazz.getMethod("getPayload", MutableDirectBuffer.class, int.class, int.class),
            new UnsafeBuffer(new byte[length]), 0, length);
    }

    private void assertRejected(
        final Class<?> clazz, final int length, final Method method, final Object... args) throws Exception
    {
        final Object decoder = wrap(clazz, length);
        final InvocationTargetException ex = assertThrows(
            InvocationTargetException.class, () -> method.invoke(decoder, args), method::toString);
        assertInstanceOf(IndexOutOfBoundsException.class, ex.getCause());
        assertEquals("length > maxValue for type: " + length, ex.getCause().getMessage());
        assertEquals(BLOCK_LENGTH, clazz.getMethod("limit").invoke(decoder));
    }

    private Class<?> compileDecoder(final String message) throws Exception
    {
        return CompilerUtil.compileInMemory(packageName + "." + message + "Decoder", sources);
    }

    private Object wrap(final Class<?> clazz, final int length) throws Exception
    {
        buffer.setMemory(0, buffer.capacity(), (byte)'x');
        buffer.putByte(BLOCK_LENGTH, (byte)length);

        final Object decoder = clazz.getConstructor().newInstance();
        clazz.getMethod("wrap", DirectBuffer.class, int.class, int.class, int.class)
            .invoke(decoder, buffer, 0, BLOCK_LENGTH, 0);
        return decoder;
    }
}
