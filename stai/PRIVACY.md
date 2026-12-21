# ST AI Privacy Policy

**Last updated: December 21, 2026**

This policy applies only to ST AI, package ID com.hamedsate.stai.

## Model download
On first use, ST AI can download the Qwen3-0.6B LiteRT-LM model from the public Hugging Face model repository. The download is approximately 328 MiB. The model file is stored in the app-private internal storage directory.

The INTERNET permission is used only for this initial model download. Once the model is downloaded, text generation runs locally on the device. Prompts and responses are not sent to an AI cloud service.

## Chat data
The current version keeps the conversation in memory while the app screen is open. It does not upload chat content or file content. Persistent chat history is not included in this version.

## File access
ST AI does not request shared-storage or all-files access. It cannot browse, move, rename, delete, or read files from ST File Manager. The two apps have separate Android package IDs and private data directories.

## Removing data
Uninstalling ST AI removes its private model and app data. Clearing ST AI app data also removes the locally downloaded model. These actions do not affect ST File Manager or its files.

## Model and license
ST AI uses the Qwen3-0.6B model artifact. See ST_AI_MODEL_NOTICE.md for model source, license, and hardware limitations.
