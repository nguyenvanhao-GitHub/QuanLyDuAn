package vn.qlda.io;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import vn.qlda.exception.BackupException;
import vn.qlda.model.BackupData;

/**
 * Đọc và ghi tệp sao lưu.
 *
 * <p>Cấu trúc tệp: mã nhận dạng (4 byte) | phiên bản (2 byte) | SHA-256 của phần dữ liệu (32 byte) |
 * độ dài (4 byte) | dữ liệu là {@link BackupData} đã tuần tự hóa rồi nén GZIP.</p>
 *
 * <p>Khi đọc, mã kiểm SHA-256 được đối chiếu trước để phát hiện tệp hỏng, sau đó
 * {@link ObjectInputFilter} chỉ cho phép giải tuần tự các lớp nằm trong danh sách trắng.</p>
 */
public final class BackupFile {

    public static final String EXTENSION = ".bak";

    private static final int MAGIC = 0x514C4441; // "QLDA"
    private static final short VERSION = 1;
    private static final int DIGEST_BYTES = 32;
    private static final int MAX_PAYLOAD = 256 * 1024 * 1024;
    private static final ObjectInputFilter ALLOWED = ObjectInputFilter.Config.createFilter(
            "maxdepth=30;vn.qlda.model.*;java.time.*;java.util.*;java.lang.*;!*");

    private BackupFile() {
    }

    public static void write(BackupData data, Path file) {
        try {
            byte[] payload = serialize(data);
            SafeFiles.write(file, temp -> {
                try (DataOutputStream out = new DataOutputStream(
                        new BufferedOutputStream(Files.newOutputStream(temp)))) {
                    out.writeInt(MAGIC);
                    out.writeShort(VERSION);
                    out.write(sha256(payload));
                    out.writeInt(payload.length);
                    out.write(payload);
                }
            });
        } catch (IOException e) {
            throw new BackupException("Không ghi được tệp sao lưu " + file.getFileName() + ": " + e.getMessage(), e);
        }
    }

    public static BackupData read(Path file) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) {
                throw new BackupException("Đây không phải tệp sao lưu của ứng dụng.");
            }
            short version = in.readShort();
            if (version != VERSION) {
                throw new BackupException("Tệp sao lưu thuộc phiên bản " + version + ", không được hỗ trợ.");
            }
            byte[] expected = in.readNBytes(DIGEST_BYTES);
            int length = in.readInt();
            if (length <= 0 || length > MAX_PAYLOAD) {
                throw new BackupException("Tệp sao lưu bị hỏng (độ dài không hợp lệ).");
            }
            byte[] payload = in.readNBytes(length);
            if (payload.length != length || !MessageDigest.isEqual(expected, sha256(payload))) {
                throw new BackupException("Tệp sao lưu bị hỏng hoặc đã bị sửa (sai mã kiểm SHA-256).");
            }
            return deserialize(payload);
        } catch (IOException | ClassNotFoundException e) {
            throw new BackupException("Không đọc được tệp sao lưu: " + e.getMessage(), e);
        }
    }

    private static byte[] serialize(BackupData data) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(new GZIPOutputStream(buffer))) {
            out.writeObject(data);
        }
        return buffer.toByteArray();
    }

    private static BackupData deserialize(byte[] payload) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new GZIPInputStream(new ByteArrayInputStream(payload)))) {
            in.setObjectInputFilter(ALLOWED);
            return (BackupData) in.readObject();
        }
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new BackupException("Máy ảo Java không hỗ trợ SHA-256", e);
        }
    }
}
