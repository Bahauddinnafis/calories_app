import ComposeApp
import CoreGraphics
import Foundation
import TensorFlowLite
import UIKit

final class TFLiteFoodModelRunner: FoodModelRunner {

    private let inputSize = 224

    func run(modelPath: String, jpegImage: Data) -> [KotlinFloat]? {
        guard let input = rgbInput(from: jpegImage) else { return nil }
        do {
            let interpreter = try Interpreter(modelPath: modelPath)
            try interpreter.allocateTensors()
            try interpreter.copy(input, toInputAt: 0)
            try interpreter.invoke()
            let output = try interpreter.output(at: 0)
            let scores = output.data.withUnsafeBytes { Array($0.bindMemory(to: Float32.self)) }
            return scores.map { KotlinFloat(value: $0) }
        } catch {
            return nil
        }
    }

    private func rgbInput(from jpegImage: Data) -> Data? {
        guard let image = UIImage(data: jpegImage)?.cgImage else { return nil }
        let bytesPerPixel = 4
        var rgba = [UInt8](repeating: 0, count: inputSize * inputSize * bytesPerPixel)
        let isDrawn = rgba.withUnsafeMutableBytes { buffer -> Bool in
            guard let context = CGContext(
                data: buffer.baseAddress,
                width: inputSize,
                height: inputSize,
                bitsPerComponent: 8,
                bytesPerRow: inputSize * bytesPerPixel,
                space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
            ) else { return false }
            context.interpolationQuality = .high
            context.draw(image, in: CGRect(x: 0, y: 0, width: inputSize, height: inputSize))
            return true
        }
        guard isDrawn else { return nil }

        var rgb = [Float32]()
        rgb.reserveCapacity(inputSize * inputSize * 3)
        for offset in stride(from: 0, to: rgba.count, by: bytesPerPixel) {
            rgb.append(Float32(rgba[offset]))
            rgb.append(Float32(rgba[offset + 1]))
            rgb.append(Float32(rgba[offset + 2]))
        }
        return rgb.withUnsafeBufferPointer { Data(buffer: $0) }
    }
}