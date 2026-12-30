package main.java.library.utils;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/** Argon2id password hashing in PHC string format. */
public final class PasswordHasher {

    private static final int MEMORY_KIB = 65_536;
    private static final int ITERATIONS = 3;
    private static final int PARALLELISM = 1;
    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH = 32;
    private static final int MAX_PASSWORD_LENGTH = 1_024;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getDecoder();

    /**
     * Hashes a non-empty password. Callers remain responsible for clearing the char
     * array.
     */
    public String hash(char[] password) {
        requirePassword(password);
        byte[] salt = new byte[SALT_LENGTH];
        byte[] output = new byte[HASH_LENGTH];
        RANDOM.nextBytes(salt);

        Argon2Parameters parameters = parameters(MEMORY_KIB, ITERATIONS, PARALLELISM, salt);
        try {
            Argon2BytesGenerator generator = new Argon2BytesGenerator();
            generator.init(parameters);
            generator.generateBytes(password, output);

            return "$argon2id$v=19$m=" + MEMORY_KIB + ",t=" + ITERATIONS + ",p=" + PARALLELISM
                    + "$" + ENCODER.encodeToString(salt)
                    + "$" + ENCODER.encodeToString(output);
        } finally {
            parameters.clear();
            java.util.Arrays.fill(salt, (byte) 0);
            java.util.Arrays.fill(output, (byte) 0);
        }
    }

    /** Returns false for malformed or unsupported stored hashes. */
    public boolean verify(char[] password, String encodedHash) {
        if (password == null || password.length > MAX_PASSWORD_LENGTH || encodedHash == null) {
            return false;
        }

        try {
            ParsedHash parsed = parse(encodedHash);
            byte[] calculated = new byte[parsed.hash().length];
            Argon2Parameters parameters = parameters(
                    parsed.memoryKiB(), parsed.iterations(), parsed.parallelism(), parsed.salt());
            try {
                Argon2BytesGenerator generator = new Argon2BytesGenerator();
                generator.init(parameters);
                generator.generateBytes(password, calculated);
                return MessageDigest.isEqual(calculated, parsed.hash());
            } finally {
                parameters.clear();
                java.util.Arrays.fill(calculated, (byte) 0);
                java.util.Arrays.fill(parsed.salt(), (byte) 0);
                java.util.Arrays.fill(parsed.hash(), (byte) 0);
            }
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static Argon2Parameters parameters(int memoryKiB, int iterations, int parallelism, byte[] salt) {
        return new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memoryKiB)
                .withIterations(iterations)
                .withParallelism(parallelism)
                .withSalt(salt)
                .build();
    }

    private static ParsedHash parse(String encodedHash) {
        String[] parts = encodedHash.split("\\$", -1);
        if (parts.length != 6 || !parts[0].isEmpty() || !"argon2id".equals(parts[1])
                || !"v=19".equals(parts[2])) {
            throw new IllegalArgumentException("Unsupported Argon2id hash format.");
        }

        int memoryKiB = -1;
        int iterations = -1;
        int parallelism = -1;
        boolean sawMemory = false;
        boolean sawIterations = false;
        boolean sawParallelism = false;
        for (String item : parts[3].split(",")) {
            String[] parameter = item.split("=", -1);
            if (parameter.length != 2) {
                throw new IllegalArgumentException("Malformed Argon2id parameters.");
            }
            switch (parameter[0]) {
                case "m" -> {
                    if (sawMemory)
                        throw new IllegalArgumentException("Duplicate Argon2id memory parameter.");
                    memoryKiB = Integer.parseInt(parameter[1]);
                    sawMemory = true;
                }
                case "t" -> {
                    if (sawIterations)
                        throw new IllegalArgumentException("Duplicate Argon2id iteration parameter.");
                    iterations = Integer.parseInt(parameter[1]);
                    sawIterations = true;
                }
                case "p" -> {
                    if (sawParallelism)
                        throw new IllegalArgumentException("Duplicate Argon2id parallelism parameter.");
                    parallelism = Integer.parseInt(parameter[1]);
                    sawParallelism = true;
                }
                default -> throw new IllegalArgumentException("Unsupported Argon2id parameter.");
            }
        }
        if (!sawMemory || !sawIterations || !sawParallelism
                || memoryKiB < 8_192 || memoryKiB > 131_072
                || iterations < 1 || iterations > 6
                || parallelism < 1 || parallelism > 4
                || memoryKiB < 8 * parallelism) {
            throw new IllegalArgumentException("Argon2id parameters are outside supported limits.");
        }

        byte[] salt = DECODER.decode(parts[4]);
        byte[] hash = DECODER.decode(parts[5]);
        if (salt.length < 16 || salt.length > 64 || hash.length < 16 || hash.length > 64
                || !ENCODER.encodeToString(salt).equals(parts[4])
                || !ENCODER.encodeToString(hash).equals(parts[5])) {
            java.util.Arrays.fill(salt, (byte) 0);
            java.util.Arrays.fill(hash, (byte) 0);
            throw new IllegalArgumentException("Malformed Argon2id salt or digest.");
        }
        return new ParsedHash(memoryKiB, iterations, parallelism, salt, hash);
    }

    private static void requirePassword(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password must not be empty.");
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must not exceed " + MAX_PASSWORD_LENGTH + " characters.");
        }
    }

    private record ParsedHash(int memoryKiB, int iterations, int parallelism, byte[] salt, byte[] hash) {
    }
}