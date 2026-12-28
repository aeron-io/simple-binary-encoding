#
# Copyright 2013-2026 Real Logic Limited.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

function(sbe_test name)
    add_executable("${name}" "${name}.cpp")
    add_dependencies(${name} gmock)
    target_include_directories("${name}"
        PRIVATE ${CXX_CODEC_TARGET_DIR}
    )
    target_compile_options("${name}" PRIVATE $<$<CXX_COMPILER_ID:AppleClang>:-Werror>)
    target_compile_options("${name}" PRIVATE $<$<CXX_COMPILER_ID:Clang>:-Werror>)
    target_compile_options("${name}" PRIVATE $<$<CXX_COMPILER_ID:GNU>:-Werror>)
    target_link_libraries("${name}" sbe gmock_main ${CMAKE_THREAD_LIBS_INIT})
    add_test(NAME ${name} COMMAND ${name} WORKING_DIRECTORY ${CXX_CODEC_TARGET_DIR})
    if (${ARGC} GREATER 1)
        add_dependencies(${name} ${ARGV1})
    endif ()
endfunction()

find_package(Java REQUIRED)

set(CODE_GENERATION_SCHEMA ${CODEC_SCHEMA_DIR}/code-generation-schema.xml)
set(COMPOSITE_ELEMENTS_SCHEMA ${CODEC_SCHEMA_DIR}/composite-elements-schema.xml)
set(COMPOSITE_OFFSETS_SCHEMA ${CODEC_SCHEMA_DIR}/composite-offsets-schema.xml)
set(MESSAGE_BLOCK_LENGTH_TEST ${CODEC_SCHEMA_DIR}/message-block-length-test.xml)
set(GROUP_WITH_DATA_SCHEMA ${CODEC_SCHEMA_DIR}/group-with-data-schema.xml)
set(DTO_SCHEMA ${CODEC_SCHEMA_DIR}/dto-test-schema.xml)
set(ISSUE835_SCHEMA ${CODEC_SCHEMA_DIR}/issue835.xml)
set(ISSUE889_SCHEMA ${CODEC_SCHEMA_DIR}/issue889.xml)
set(JSON_CHAR_SCHEMA ${CODEC_SCHEMA_DIR}/json-char-schema.xml)
set(FLOATING_POINT_INFINITY_SCHEMA ${CODEC_SCHEMA_DIR}/floating-point-infinity-schema.xml)
set(ACCESS_ORDER_SCHEMA ${CODEC_SCHEMA_DIR}/field-order-check-schema.xml)
set(VERSIONED_MESSAGE_V1_SCHEMA ${CODEC_SCHEMA_DIR}/versioned-message-v1.xml)
set(VERSIONED_MESSAGE_V2_SCHEMA ${CODEC_SCHEMA_DIR}/versioned-message-v2.xml)
set(UINT64_LENGTH_SCHEMA ${CODEC_SCHEMA_DIR}/uint64-length-schema.xml)
set(UINT64_VAR_DATA_LENGTH_SCHEMA ${CODEC_SCHEMA_DIR}/uint64-var-data-length-schema.xml)

set(GENERATED_CODECS
    ${CXX_CODEC_TARGET_DIR}
)

add_custom_command(
    OUTPUT ${GENERATED_CODECS}
    DEPENDS ${CODE_GENERATION_SCHEMA}
        ${COMPOSITE_ELEMENTS_SCHEMA}
        ${COMPOSITE_OFFSETS_SCHEMA}
        ${MESSAGE_BLOCK_LENGTH_TEST}
        ${GROUP_WITH_DATA_SCHEMA}
        ${DTO_SCHEMA}
        ${ISSUE835_SCHEMA}
        ${ISSUE889_SCHEMA}
        ${JSON_CHAR_SCHEMA}
        ${FLOATING_POINT_INFINITY_SCHEMA}
        ${ACCESS_ORDER_SCHEMA}
        ${VERSIONED_MESSAGE_V1_SCHEMA}
        ${VERSIONED_MESSAGE_V2_SCHEMA}
        ${UINT64_LENGTH_SCHEMA}
        ${UINT64_VAR_DATA_LENGTH_SCHEMA}
    sbe-jar ${SBE_JAR}
    COMMAND
        ${Java_JAVA_EXECUTABLE} --add-opens java.base/jdk.internal.misc=ALL-UNNAMED
            -Dsbe.output.dir=${CXX_CODEC_TARGET_DIR}
            -Dsbe.generate.ir="true"
            -Dsbe.target.language="cpp"
            -Dsbe.generate.precedence.checks="true"
            -Dsbe.precedence.checks.flag.name="SBE_ENABLE_PRECEDENCE_CHECKS_IN_TESTS"
            -Dsbe.cpp.disable.implicit.copying="true"
            -Dsbe.keyword.append.token="X"
            -Dsbe.cpp.generate.dtos="true"
            -jar ${SBE_JAR}
            ${CODE_GENERATION_SCHEMA}
            ${COMPOSITE_OFFSETS_SCHEMA}
            ${MESSAGE_BLOCK_LENGTH_TEST}
            ${GROUP_WITH_DATA_SCHEMA}
            ${COMPOSITE_ELEMENTS_SCHEMA}
            ${DTO_SCHEMA}
            ${ISSUE835_SCHEMA}
            ${ISSUE889_SCHEMA}
            ${JSON_CHAR_SCHEMA}
            ${FLOATING_POINT_INFINITY_SCHEMA}
            ${ACCESS_ORDER_SCHEMA}
            ${VERSIONED_MESSAGE_V1_SCHEMA}
            ${VERSIONED_MESSAGE_V2_SCHEMA}
            ${UINT64_LENGTH_SCHEMA}
            ${UINT64_VAR_DATA_LENGTH_SCHEMA}
)

add_custom_target(codecs DEPENDS ${GENERATED_CODECS})

# codec tests
sbe_test(BoundsCheckTest codecs)
sbe_test(CodeGenTest codecs)
sbe_test(CompositeOffsetsCodeGenTest codecs)
sbe_test(CompositeOffsetsIrTest codecs)
sbe_test(MessageBlockLengthTest codecs)
sbe_test(GroupWithDataTest codecs)
sbe_test(Rc3OtfFullIrTest codecs)
sbe_test(CompositeElementsTest codecs)
sbe_test(Issue835Test codecs)
sbe_test(Issue889Test codecs)
sbe_test(JsonCharTest codecs)
sbe_test(InfinityTest codecs)
sbe_test(FieldAccessOrderCheckTest codecs)
target_compile_definitions(FieldAccessOrderCheckTest PRIVATE SBE_ENABLE_PRECEDENCE_CHECKS_IN_TESTS)
sbe_test(VersionedMessageTest codecs)
sbe_test(Uint64LengthTest codecs)
sbe_test(VarDataUint64LengthTest codecs)
sbe_test(VarDataUint64LengthNoBoundsCheckTest codecs)

# OtfMessageEncoderTest lives in the otf/ subdirectory and provides its own main() that takes the
# IR file path as argv[1]; it is handed the generated code-generation-schema IR.
add_executable(OtfMessageEncoderTest otf/OtfMessageEncoderTest.cpp)
add_dependencies(OtfMessageEncoderTest gmock codecs)
target_include_directories(OtfMessageEncoderTest PRIVATE ${CXX_CODEC_TARGET_DIR})
target_compile_options(OtfMessageEncoderTest PRIVATE $<$<CXX_COMPILER_ID:AppleClang>:-Werror>)
target_compile_options(OtfMessageEncoderTest PRIVATE $<$<CXX_COMPILER_ID:Clang>:-Werror>)
target_compile_options(OtfMessageEncoderTest PRIVATE $<$<CXX_COMPILER_ID:GNU>:-Werror>)
target_link_libraries(OtfMessageEncoderTest sbe gmock_main ${CMAKE_THREAD_LIBS_INIT})
add_test(
    NAME OtfMessageEncoderTest
    COMMAND OtfMessageEncoderTest ${CXX_CODEC_TARGET_DIR}/code-generation-schema.sbeir
    WORKING_DIRECTORY ${CXX_CODEC_TARGET_DIR})
# ---------------------------------------------------------------------------------------------------
# sbe.cpp.generate.enum.parse: compile-and-run test for the generated fromString()/operator>>.
# Regenerates the code-generation schema into its own directory with the option enabled.
# ---------------------------------------------------------------------------------------------------
set(ENUM_PARSE_DIR ${CODEC_TARGET_DIR}/cpp_enum_parse)
add_custom_command(
    OUTPUT ${ENUM_PARSE_DIR}
    DEPENDS ${CODE_GENERATION_SCHEMA} sbe-jar ${SBE_JAR}
    COMMAND
        ${Java_JAVA_EXECUTABLE} --add-opens java.base/jdk.internal.misc=ALL-UNNAMED
            -Dsbe.output.dir=${ENUM_PARSE_DIR}
            -Dsbe.target.language=cpp
            -Dsbe.keyword.append.token=X
            -Dsbe.cpp.generate.enum.parse=true
            -jar ${SBE_JAR}
            ${CODE_GENERATION_SCHEMA}
)
add_custom_target(codecs_enum_parse DEPENDS ${ENUM_PARSE_DIR})

add_executable(CppEnumParseTest CppEnumParseTest.cpp)
add_dependencies(CppEnumParseTest gmock codecs_enum_parse)
target_compile_features(CppEnumParseTest PRIVATE cxx_std_17)
target_include_directories(CppEnumParseTest PRIVATE ${ENUM_PARSE_DIR})
target_compile_options(CppEnumParseTest PRIVATE $<$<CXX_COMPILER_ID:AppleClang>:-Werror>)
target_compile_options(CppEnumParseTest PRIVATE $<$<CXX_COMPILER_ID:Clang>:-Werror>)
target_compile_options(CppEnumParseTest PRIVATE $<$<CXX_COMPILER_ID:GNU>:-Werror>)
target_link_libraries(CppEnumParseTest gmock_main ${CMAKE_THREAD_LIBS_INIT})
add_test(NAME CppEnumParseTest COMMAND CppEnumParseTest)

if (CMAKE_CXX_COMPILER_ID STREQUAL "GNU")
    # Check if the GCC version supports C++17
    if (CMAKE_CXX_COMPILER_VERSION VERSION_GREATER_EQUAL "7.0")
        sbe_test(DtoTest codecs)
        target_compile_features(DtoTest PRIVATE cxx_std_17)
    endif()

    # Check if the GCC version supports C++20
    if (CMAKE_CXX_COMPILER_VERSION VERSION_GREATER_EQUAL "11.0")
        target_compile_features(CodeGenTest PRIVATE cxx_std_20)
    endif()
endif()

if (CMAKE_CXX_COMPILER_ID STREQUAL "CLang")
    # Check if CLang version supports C++17
    if (CMAKE_CXX_COMPILER_VERSION VERSION_GREATER_EQUAL "4.0")
        sbe_test(DtoTest codecs)
        target_compile_features(DtoTest PRIVATE cxx_std_17)
    endif()

    # Check if CLang version supports C++20
    if (CMAKE_CXX_COMPILER_VERSION VERSION_GREATER_EQUAL "10.0")
        target_compile_features(CodeGenTest PRIVATE cxx_std_20)
    endif()
endif()

if (CMAKE_CXX_COMPILER_ID STREQUAL "MSVC")
    # Check if MSVC version supports C++17 / C++20
    if (CMAKE_CXX_COMPILER_VERSION VERSION_GREATER_EQUAL "19.14")
        sbe_test(DtoTest codecs)
        target_compile_options(DtoTest PRIVATE /std:c++17)
        target_compile_options(CodeGenTest PRIVATE /std:c++20)
    endif()
endif()
