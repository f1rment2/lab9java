import java.io.*;

public class ProtoBufSimulator {
    // Упаковка строки в бинарную структуру (Tag - Length - Value)
    public static byte[] serialize(String command) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);

        dos.writeByte(0x0A); // Имитация тега поля в ProtoBuf
        byte[] textBytes = command.getBytes("UTF-8");
        dos.writeInt(textBytes.length); // Записываем длину
        dos.write(textBytes); // Записываем саму команду

        return baos.toByteArray();
    }

    // Распаковка бинарной структуры обратно в текстовую строку
    public static String deserialize(byte[] protobufBytes) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(protobufBytes);
        DataInputStream dis = new DataInputStream(bais);

        if (dis.readByte() == 0x0A) {
            int length = dis.readInt();
            byte[] textBytes = new byte[length];
            dis.readFully(textBytes);
            return new String(textBytes, "UTF-8");
        }
        throw new IOException("Некорректный бинарный пакет данных");
    }
}