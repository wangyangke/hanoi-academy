import Foundation
import Vision
import ImageIO
let args = CommandLine.arguments
if args.count != 3 { print("Usage: swift scripts/check_tutorial_frame.swift PNG EXPECTED_TEXT"); exit(2) }
let request = VNRecognizeTextRequest()
request.recognitionLevel = .accurate
request.recognitionLanguages = ["zh-Hans", "en-US"]
request.usesLanguageCorrection = false
try VNImageRequestHandler(url: URL(fileURLWithPath: args[1])).perform([request])
let lines = (request.results ?? []).compactMap { $0.topCandidates(1).first?.string }
print(lines.joined(separator: "\n"))
let normalized = lines.joined().replacingOccurrences(of: " ", with: "")
if !normalized.contains(args[2]) { print("FAIL: visible frame missing \(args[2])"); exit(1) }
print("PASS: visible frame contains \(args[2])")
