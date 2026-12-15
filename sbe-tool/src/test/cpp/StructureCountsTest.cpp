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

#include <cstring>

#include <gtest/gtest.h>

#include "structure_counts/Order.h"
#include "structure_counts/Ping.h"
#include "uint64_length/Uint64Lengths.h"

using namespace structure_counts;

template<typename T>
class HasStructureCounts
{
    template<typename U>
    static char test(decltype(&U::sbeNumGroups), decltype(&U::sbeNumVarDataFields));

    template<typename U>
    static long test(...);

public:
    static const bool value = sizeof(test<T>(nullptr, nullptr)) == sizeof(char);
};

static const std::uint8_t STALE_BYTE = 0xAB;

class StructureCountsTest : public testing::Test
{
public:
    char m_buffer[2048] = {};

    void SetUp() override
    {
        std::memset(m_buffer, STALE_BYTE, sizeof(m_buffer));
    }
};

TEST_F(StructureCountsTest, shouldCountRootLevelGroupsAndVarDataOnly)
{
    EXPECT_EQ(Order::sbeNumGroups(), 2u);
    EXPECT_EQ(Order::sbeNumVarDataFields(), 2u);
    EXPECT_EQ(Order::Legs::sbeNumGroups(), 1u);
    EXPECT_EQ(Order::Legs::sbeNumVarDataFields(), 1u);
    EXPECT_EQ(Order::Legs::Fills::sbeNumGroups(), 0u);
    EXPECT_EQ(Order::Legs::Fills::sbeNumVarDataFields(), 0u);
    EXPECT_EQ(Order::Tags::sbeNumGroups(), 0u);
    EXPECT_EQ(Order::Tags::sbeNumVarDataFields(), 0u);
    EXPECT_EQ(Ping::sbeNumGroups(), 0u);
    EXPECT_EQ(Ping::sbeNumVarDataFields(), 0u);
}

TEST_F(StructureCountsTest, shouldWriteStructureCountsWhenApplyingHeader)
{
    Order order;
    order.wrapAndApplyHeader(m_buffer, 0, sizeof(m_buffer));

    MessageHeader header(m_buffer, sizeof(m_buffer));
    EXPECT_EQ(header.blockLength(), Order::sbeBlockLength());
    EXPECT_EQ(header.templateId(), Order::sbeTemplateId());
    EXPECT_EQ(header.numGroups(), 2u);
    EXPECT_EQ(header.numVarDataFields(), 2u);

    Ping ping;
    ping.wrapAndApplyHeader(m_buffer, 0, sizeof(m_buffer));
    EXPECT_EQ(header.numGroups(), 0u);
    EXPECT_EQ(header.numVarDataFields(), 0u);
}

TEST_F(StructureCountsTest, shouldWriteStructureCountsInGroupDimensions)
{
    Order order;
    order.wrapAndApplyHeader(m_buffer, 0, sizeof(m_buffer)).id(1);

    const std::uint64_t legsDimensionsOffset = order.sbePosition();
    Order::Legs &legs = order.legsCount(1).next().legId(7);

    const std::uint64_t fillsDimensionsOffset = order.sbePosition();
    legs.fillsCount(1).next().qty(100);
    legs.putLegNote(std::string("leg"));

    const std::uint64_t tagsDimensionsOffset = order.sbePosition();
    order.tagsCount(1).next().tag(3);
    order.putAccount(std::string("account"));
    order.putNote(std::string("note"));

    GroupSizeEncoding legsDimensions(m_buffer, legsDimensionsOffset, sizeof(m_buffer), Order::sbeSchemaVersion());
    EXPECT_EQ(legsDimensions.numInGroup(), 1u);
    EXPECT_EQ(legsDimensions.numGroups(), 1u);
    EXPECT_EQ(legsDimensions.numVarDataFields(), 1u);

    GroupSizeEncoding fillsDimensions(m_buffer, fillsDimensionsOffset, sizeof(m_buffer), Order::sbeSchemaVersion());
    EXPECT_EQ(fillsDimensions.numInGroup(), 1u);
    EXPECT_EQ(fillsDimensions.numGroups(), 0u);
    EXPECT_EQ(fillsDimensions.numVarDataFields(), 0u);

    GroupSizeEncoding tagsDimensions(m_buffer, tagsDimensionsOffset, sizeof(m_buffer), Order::sbeSchemaVersion());
    EXPECT_EQ(tagsDimensions.numInGroup(), 1u);
    EXPECT_EQ(tagsDimensions.numGroups(), 0u);
    EXPECT_EQ(tagsDimensions.numVarDataFields(), 0u);

    Order decoder;
    decoder.wrapForDecode(
        m_buffer,
        MessageHeader::encodedLength(),
        Order::sbeBlockLength(),
        Order::sbeSchemaVersion(),
        sizeof(m_buffer));
    EXPECT_EQ(decoder.id(), 1u);
    Order::Legs &decodedLegs = decoder.legs();
    EXPECT_EQ(decodedLegs.next().legId(), 7u);
    EXPECT_EQ(decodedLegs.fills().next().qty(), 100u);
    EXPECT_EQ(decodedLegs.getLegNoteAsString(), "leg");
    EXPECT_EQ(decoder.tags().next().tag(), 3u);
    EXPECT_EQ(decoder.getAccountAsString(), "account");
    EXPECT_EQ(decoder.getNoteAsString(), "note");
}

TEST_F(StructureCountsTest, shouldNotGenerateStructureCountsWithoutHeaderFields)
{
    EXPECT_TRUE(HasStructureCounts<Order>::value);
    EXPECT_TRUE(HasStructureCounts<Order::Legs>::value);
    EXPECT_FALSE(HasStructureCounts<uint64_length::Uint64Lengths>::value);
    EXPECT_FALSE(HasStructureCounts<uint64_length::Uint64Lengths::Entries>::value);
}
