using System;
using Microsoft.VisualStudio.TestTools.UnitTesting;
using Org.SbeTool.Sbe.Dll;
using Var.Data.Max.Length;

namespace Org.SbeTool.Sbe.Tests
{
    [TestClass]
    public class VarDataMaxLengthTests
    {
        private const int BlockLength = 4;
        private const int DefaultMaxLength = 254;
        private const int SchemaMaxLength = 10;

        [TestMethod]
        public void DecodesLengthAtMaxValue()
        {
            Assert.AreEqual(DefaultMaxLength, DecodeDefaultMax(DefaultMaxLength).GetPayload(new byte[300]));
            Assert.AreEqual(DefaultMaxLength, DecodeDefaultMax(DefaultMaxLength).GetPayloadBytes().Length);
            Assert.AreEqual(DefaultMaxLength, DecodeDefaultMax(DefaultMaxLength).GetPayload().Length);
            Assert.AreEqual(SchemaMaxLength, DecodeSchemaMax(SchemaMaxLength).GetPayload(new byte[300]));
            Assert.AreEqual(SchemaMaxLength, DecodeSchemaMax(SchemaMaxLength).GetPayloadBytes().Length);
            Assert.AreEqual(SchemaMaxLength, DecodeSchemaMax(SchemaMaxLength).GetPayload().Length);
        }

        [TestMethod]
        public void RejectsDecodingLengthAboveMaxValue()
        {
            const int aboveDefault = DefaultMaxLength + 1;
            AssertRejected(() => DecodeDefaultMax(aboveDefault).GetPayload(new byte[300]));
            AssertRejected(() => DecodeDefaultMax(aboveDefault).GetPayloadBytes());
            AssertRejected(() => DecodeDefaultMax(aboveDefault).GetPayload());

            const int aboveSchema = SchemaMaxLength + 1;
            AssertRejected(() => DecodeSchemaMax(aboveSchema).GetPayload(new byte[300]));
            AssertRejected(() => DecodeSchemaMax(aboveSchema).GetPayloadBytes());
            AssertRejected(() => DecodeSchemaMax(aboveSchema).GetPayload());
        }

        [TestMethod]
        public void EncodesLengthUpToMaxValue()
        {
            Assert.AreEqual(DefaultMaxLength, EncodeDefaultMax().SetPayload(new byte[DefaultMaxLength]));
            EncodeDefaultMax().SetPayload(new string('x', DefaultMaxLength));
            Assert.AreEqual(SchemaMaxLength, EncodeSchemaMax().SetPayload(new byte[SchemaMaxLength]));
            EncodeSchemaMax().SetPayload(new string('x', SchemaMaxLength));

            AssertRejected(() => EncodeDefaultMax().SetPayload(new byte[DefaultMaxLength + 1]));
            AssertRejected(() => EncodeDefaultMax().SetPayload(new string('x', DefaultMaxLength + 1)));
            AssertRejected(() => EncodeSchemaMax().SetPayload(new byte[SchemaMaxLength + 1]));
            AssertRejected(() => EncodeSchemaMax().SetPayload(new string('x', SchemaMaxLength + 1)));
        }

        [TestMethod]
        public void RejectedStringLeavesBufferUnchanged()
        {
            var bytes = new byte[64];
            var message = new SchemaMax();
            message.WrapForEncode(new DirectBuffer(bytes), 0);

            AssertRejected(() => message.SetPayload(new string('x', SchemaMaxLength + 1)));
            CollectionAssert.AreEqual(new byte[64], bytes);
            Assert.AreEqual(BlockLength, message.Limit);
        }

        [TestMethod]
        public void ToStringRejectsRawDataLengthAboveMaxValue()
        {
            StringAssert.Contains(DecodeRawData(4).ToString(), "4 bytes of raw data");
            AssertRejected(() => DecodeRawData(1073741825).ToString());
            AssertRejected(() => DecodeRawData(uint.MaxValue).ToString());
        }

        [TestMethod]
        public void ToStringRejectsUint64LengthThatDoesNotFitInInt()
        {
            StringAssert.Contains(DecodeWideRawData(4).ToString(), "4 bytes of raw data");
            AssertRejected(() => DecodeWideRawData(1UL << 32).ToString());
            AssertRejected(() => DecodeWideRawData(ulong.MaxValue).ToString());
        }

        private static void AssertRejected(Action action)
        {
            var exception = Assert.ThrowsException<IndexOutOfRangeException>(action);
            StringAssert.StartsWith(exception.Message, "length > maxValue for type: ");
        }

        private static DirectBuffer Message(int length)
        {
            var bytes = new byte[512];
            Array.Fill(bytes, (byte)'x');
            bytes[BlockLength] = (byte)length;
            return new DirectBuffer(bytes);
        }

        private static DefaultMax DecodeDefaultMax(int length)
        {
            var message = new DefaultMax();
            message.WrapForDecode(Message(length), 0, BlockLength, 0);
            return message;
        }

        private static SchemaMax DecodeSchemaMax(int length)
        {
            var message = new SchemaMax();
            message.WrapForDecode(Message(length), 0, BlockLength, 0);
            return message;
        }

        private static Issue488.Issue488 DecodeRawData(uint length)
        {
            var buffer = new DirectBuffer(new byte[64]);
            buffer.Uint32PutBigEndian(0, length);
            var message = new Issue488.Issue488();
            message.WrapForDecode(buffer, 0, 0, 0);
            return message;
        }

        private static Raw.Data.Uint64.Length.RawData DecodeWideRawData(ulong length)
        {
            var buffer = new DirectBuffer(new byte[64]);
            buffer.Uint64PutLittleEndian(0, length);
            var message = new Raw.Data.Uint64.Length.RawData();
            message.WrapForDecode(buffer, 0, 0, 0);
            return message;
        }

        private static DefaultMax EncodeDefaultMax()
        {
            var message = new DefaultMax();
            message.WrapForEncode(Message(0), 0);
            return message;
        }

        private static SchemaMax EncodeSchemaMax()
        {
            var message = new SchemaMax();
            message.WrapForEncode(Message(0), 0);
            return message;
        }
    }
}
