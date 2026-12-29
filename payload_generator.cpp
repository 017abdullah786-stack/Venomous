#include <cstdint>
#include <vector>
#include <string>
#include <stdexcept>

namespace venomous {

constexpr uint8_t XOR_KEY = 0x5A;

std::vector<uint8_t> generateDiagnosticPayload(
    const std::string& type,
    const std::string& host,
    int port
) {
    if (port < 1 || port > 65535)
        throw std::invalid_argument("Invalid port");

    if (type != "DIAGNOSTIC")
        throw std::invalid_argument("Unsupported payload");

    std::vector<uint8_t> data = {
        0x56, 0x45, 0x4E, 0x4F,
        0x4D, 0x4F, 0x55, 0x53
    };

    for (auto& byte : data)
        byte ^= XOR_KEY;

    return data;
}

}
