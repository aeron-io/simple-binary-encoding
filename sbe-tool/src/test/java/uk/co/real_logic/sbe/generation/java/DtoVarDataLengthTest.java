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

import dto_test.ExtendedCarDecoder;
import dto_test.ExtendedCarDto;
import dto_test.ExtendedCarEncoder;
import org.agrona.DirectBuffer;
import org.agrona.MutableDirectBuffer;
import org.agrona.concurrent.UnsafeBuffer;
import org.agrona.generation.CompilerUtil;
import org.agrona.generation.StringWriterOutputManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xml.sax.InputSource;
import uk.co.real_logic.sbe.ir.Ir;
import uk.co.real_logic.sbe.xml.IrGenerator;
import uk.co.real_logic.sbe.xml.ParserOptions;

import java.io.StringReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteOrder;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static uk.co.real_logic.sbe.xml.XmlSchemaParser.parse;

class DtoVarDataLengthTest
{
    private static final int MAX_FITTING_LENGTH = 8;
    // added5 (uint32 length) and varCharData (uint16 length) follow activationCode, both left empty.
    private static final int TRAILING_HEADERS_LENGTH = 4 + 2;

    private static final int GROUP_HEADER_LENGTH = 4;
    private static final String GROUP_SCHEMA =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
        "<sbe:messageSchema xmlns:sbe=\"http://fixprotocol.io/2016/sbe\" package=\"dto.group.data\"\n" +
        "                   id=\"1\" version=\"0\" byteOrder=\"littleEndian\">\n" +
        "    <types>\n" +
        "        <composite name=\"messageHeader\">\n" +
        "            <type name=\"blockLength\" primitiveType=\"uint16\"/>\n" +
        "            <type name=\"templateId\" primitiveType=\"uint16\"/>\n" +
        "            <type name=\"schemaId\" primitiveType=\"uint16\"/>\n" +
        "            <type name=\"version\" primitiveType=\"uint16\"/>\n" +
        "        </composite>\n" +
        "        <composite name=\"groupSizeEncoding\">\n" +
        "            <type name=\"blockLength\" primitiveType=\"uint16\"/>\n" +
        "            <type name=\"numInGroup\" primitiveType=\"uint16\"/>\n" +
        "        </composite>\n" +
        "        <composite name=\"rawData\">\n" +
        "            <type name=\"length\" primitiveType=\"uint32\" maxValue=\"1073741824\"/>\n" +
        "            <type name=\"varData\" primitiveType=\"uint8\" length=\"0\"/>\n" +
        "        </composite>\n" +
        "    </types>\n" +
        "    <sbe:message name=\"Holder\" id=\"1\">\n" +
        "        <group name=\"items\" id=\"1\" dimensionType=\"groupSizeEncoding\">\n" +
        "            <data name=\"payload\" id=\"2\" type=\"rawData\"/>\n" +
        "        </group>\n" +
        "    </sbe:message>\n" +
        "</sbe:messageSchema>\n";

    // ExtendedCar with empty groups and strings, whose activationCode length prefix is followed by
    // MAX_FITTING_LENGTH bytes and the empty trailing var data.
    private static UnsafeBuffer carWithActivationCodeLength(final int length)
    {
        final UnsafeBuffer buffer = new UnsafeBuffer(new byte[256]);
        final ExtendedCarEncoder encoder = new ExtendedCarEncoder().wrap(buffer, 0);
        encoder.fuelFiguresCount(0);
        encoder.performanceFiguresCount(0);
        encoder.manufacturer("");
        encoder.model("");
        final int activationCodeOffset = encoder.limit();

        final UnsafeBuffer message = new UnsafeBuffer(
            new byte[activationCodeOffset + 4 + MAX_FITTING_LENGTH + TRAILING_HEADERS_LENGTH]);
        message.putBytes(0, buffer, 0, activationCodeOffset);
        message.putInt(activationCodeOffset, length, ByteOrder.LITTLE_ENDIAN);
        return message;
    }

    @ParameterizedTest
    @ValueSource(ints = { Integer.MAX_VALUE, -1, MAX_FITTING_LENGTH + TRAILING_HEADERS_LENGTH + 1 })
    void shouldRejectByteArrayLengthBeyondBufferBeforeAllocating(final int length)
    {
        final UnsafeBuffer buffer = carWithActivationCodeLength(length);

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> ExtendedCarDto.decodeFrom(
                buffer, 0, ExtendedCarDecoder.BLOCK_LENGTH, ExtendedCarDecoder.SCHEMA_VERSION));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 3, MAX_FITTING_LENGTH })
    void shouldDecodeByteArrayThatFitsInBuffer(final int length)
    {
        final UnsafeBuffer buffer = carWithActivationCodeLength(length);
        final byte[] expected = new byte[length];
        for (int i = 0; i < length; i++)
        {
            expected[i] = (byte)(i + 1);
        }
        buffer.putBytes(buffer.capacity() - TRAILING_HEADERS_LENGTH - MAX_FITTING_LENGTH, expected);

        final ExtendedCarDto dto = ExtendedCarDto.decodeFrom(
            buffer, 0, ExtendedCarDecoder.BLOCK_LENGTH, ExtendedCarDecoder.SCHEMA_VERSION);

        assertArrayEquals(expected, dto.activationCode());
    }

    @ParameterizedTest
    @ValueSource(ints = { Integer.MAX_VALUE, -1, 4 })
    void shouldRejectByteArrayLengthBeyondBufferInGroup(final int length) throws Exception
    {
        final Method decodeFrom = compileGroupDto().getMethod(
            "decodeFrom", DirectBuffer.class, int.class, int.class, int.class);
        final UnsafeBuffer buffer = groupWithPayload(length, new byte[3]);

        final InvocationTargetException ex = assertThrows(
            InvocationTargetException.class, () -> decodeFrom.invoke(null, buffer, 0, 0, 0));
        assertInstanceOf(IndexOutOfBoundsException.class, ex.getCause());
    }

    @Test
    void shouldDecodeByteArrayInGroup() throws Exception
    {
        final Class<?> dtoClass = compileGroupDto();
        final byte[] expected = { 1, 2, 3 };
        final Object dto = dtoClass
            .getMethod("decodeFrom", DirectBuffer.class, int.class, int.class, int.class)
            .invoke(null, groupWithPayload(expected.length, expected), 0, 0, 0);

        final Object item = ((List<?>)dtoClass.getMethod("items").invoke(dto)).get(0);
        assertArrayEquals(expected, (byte[])item.getClass().getMethod("payload").invoke(item));
    }

    private static UnsafeBuffer groupWithPayload(final int length, final byte[] payload)
    {
        final UnsafeBuffer buffer = new UnsafeBuffer(new byte[GROUP_HEADER_LENGTH + 4 + payload.length]);
        buffer.putShort(2, (short)1, ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(GROUP_HEADER_LENGTH, length, ByteOrder.LITTLE_ENDIAN);
        buffer.putBytes(GROUP_HEADER_LENGTH + 4, payload);
        return buffer;
    }

    private static Class<?> compileGroupDto() throws Exception
    {
        final ParserOptions options = ParserOptions.builder().stopOnError(true).build();
        final Ir ir = new IrGenerator().generate(parse(new InputSource(new StringReader(GROUP_SCHEMA)), options));

        final StringWriterOutputManager outputManager = new StringWriterOutputManager();
        outputManager.setPackageName(ir.applicableNamespace());
        new JavaGenerator(
            ir, MutableDirectBuffer.class.getName(), DirectBuffer.class.getName(), false, false, false, outputManager)
            .generate();
        new JavaDtoGenerator(ir, false, outputManager).generate();

        return CompilerUtil.compileInMemory(ir.applicableNamespace() + ".HolderDto", outputManager.getSources());
    }
}
