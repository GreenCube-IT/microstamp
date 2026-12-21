import { ModalConfirm } from "@components/Modal";
import {
	controlStructureQueryKey,
	getControlStructure,
	saveControlStructure
} from "@http/Step2/ControlStructures";
import {
	deleteControlStructureImage,
	getControlStructureImages,
	saveControlStructureImage
} from "@http/Step2/ControlStructureImage";
import type { IComponentType } from "@interfaces/IStep2/IComponent";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import CanvasToolbar from "./components/CanvasToolbar";
import ComponentPalette from "./components/ComponentPalette";
import PropertiesPanel from "./components/PropertiesPanel";
import {
	createControlStructureImageFile,
	exportControlStructure
} from "./canvas/exportCanvas";
import type { CanvasExportFormat } from "./canvas/exportCanvas";
import {
	mapCanvasSnapshotToControlStructureInsertDto,
	mapControlStructureToCanvasData
} from "./adapters/controlStructureAdapter";
import useVisualControlStructure from "./hooks/useVisualControlStructure";
import styles from "./VisualControlStructure.module.css";
import "jointjs/dist/joint.min.css";

interface VisualControlStructureProps {
	analysisId: string;
	isActive: boolean;
	isDirty: boolean;
	environmentIncluded: boolean;
	onDirtyChange: (dirty: boolean) => void;
	onEnvironmentIncludedChange: (included: boolean) => void;
	onActionsReady: (actions: VisualControlStructureActions) => void;
}

export interface VisualControlStructureActions {
	save: () => Promise<boolean>;
	discard: () => Promise<boolean>;
	export: (format: CanvasExportFormat) => Promise<void>;
	requestImageReplacement: () => void;
}

function VisualControlStructure({
	analysisId,
	isActive,
	isDirty,
	environmentIncluded,
	onDirtyChange,
	onEnvironmentIncludedChange,
	onActionsReady
}: VisualControlStructureProps) {
	const structureQuery = useQuery({
		queryKey: controlStructureQueryKey(analysisId),
		queryFn: async () =>
			mapControlStructureToCanvasData(await getControlStructure(analysisId)),
		enabled: isActive,
		refetchOnWindowFocus: false
	});

	if (structureQuery.isPending) {
		return <p role="status">Loading control structure...</p>;
	}

	if (structureQuery.isError && !structureQuery.data) {
		const message = structureQuery.error instanceof Error
			? structureQuery.error.message
			: "Unknown error";
		return <p role="alert">Could not load control structure: {message}</p>;
	}
	if (!structureQuery.data) return <p role="status">Loading control structure...</p>;

	return (
		<LoadedVisualControlStructure
			analysisId={analysisId}
			initialData={structureQuery.data}
			isDirty={isDirty}
			isActive={isActive}
			onDirtyChange={onDirtyChange}
			environmentIncluded={environmentIncluded}
			onEnvironmentIncludedChange={onEnvironmentIncludedChange}
			onActionsReady={onActionsReady}
			loadError={structureQuery.isError ? structureQuery.error : null}
		/>
	);
}

interface LoadedVisualControlStructureProps extends Pick<
	VisualControlStructureProps,
	| "environmentIncluded"
	| "onEnvironmentIncludedChange"
	| "onDirtyChange"
	| "onActionsReady"
	| "isDirty"
	| "isActive"
> {
	analysisId: string;
	initialData: ReturnType<typeof mapControlStructureToCanvasData>;
	loadError: Error | null;
}

function LoadedVisualControlStructure({
	analysisId,
	initialData,
	isDirty,
	isActive,
	environmentIncluded,
	onDirtyChange,
	onEnvironmentIncludedChange,
	onActionsReady,
	loadError
}: LoadedVisualControlStructureProps) {
	const [clearConfirmationOpen, setClearConfirmationOpen] = useState(false);
	const [isSaving, setIsSaving] = useState(false);
	const [canonicalReloadRequired, setCanonicalReloadRequired] = useState(false);
	const [isReplacingImage, setIsReplacingImage] = useState(false);
	const [replaceImageConfirmationOpen, setReplaceImageConfirmationOpen] = useState(false);
	const queryClient = useQueryClient();
	const lastDataRef = useRef(initialData);
	const editor = useVisualControlStructure({
		environmentIncluded,
		onEnvironmentIncludedChange,
		onDirtyChange,
		paperHostClassName: styles.paper_host,
		initialData
	});
	useEffect(() => {
		if (lastDataRef.current === initialData) return;
		lastDataRef.current = initialData;
		if (!isDirty) editor.loadSnapshot(initialData);
	}, [initialData, isDirty]);

	const clearDiagram = () => {
		editor.clearDiagram();
		setClearConfirmationOpen(false);
	};
	const reloadCanonicalStructure = async () => {
		try {
			const canonicalData = await queryClient.fetchQuery({
				queryKey: controlStructureQueryKey(analysisId),
				queryFn: async () =>
					mapControlStructureToCanvasData(await getControlStructure(analysisId)),
				staleTime: 0
			});
			lastDataRef.current = canonicalData;
			editor.loadSnapshot(canonicalData);
			setCanonicalReloadRequired(false);
			onDirtyChange(false);
			return true;
		} catch (error) {
			console.error(error);
			toast.error(
				error instanceof Error
					? `Could not reload the saved control structure: ${error.message}`
					: "Could not reload the saved control structure."
			);
			return false;
		}
	};
	const handleSave = async (): Promise<boolean> => {
		if (isSaving) return false;
		if (canonicalReloadRequired) {
			toast.error("Reload the saved structure before saving pending changes.");
			return false;
		}
		if (editor.draft && editor.selectedItem) {
			if (editor.validationMessage) {
				toast.error(editor.validationMessage);
				return false;
			}
			editor.applyDraft();
		}
		setIsSaving(true);

		try {
			const payload = mapCanvasSnapshotToControlStructureInsertDto(
				analysisId,
				editor.getSnapshot()
			);
			const canonicalSnapshot = await saveControlStructure(payload);
			setCanonicalReloadRequired(true);
			await Promise.all([
				queryClient.invalidateQueries({ queryKey: ["analysis-components"] }),
				queryClient.invalidateQueries({ queryKey: ["components-select-options"] }),
				queryClient.invalidateQueries({ queryKey: ["analysis-connections"] }),
				queryClient.invalidateQueries({
					queryKey: ["component-dependencies-connections"]
				})
			]);

			try {
				const canonicalData = mapControlStructureToCanvasData(
					canonicalSnapshot,
					initialData.persistedLayout
				);
				queryClient.setQueryData(controlStructureQueryKey(analysisId), canonicalData);
				lastDataRef.current = canonicalData;
				editor.loadSnapshot(canonicalData);
				setCanonicalReloadRequired(false);
				onDirtyChange(false);
			} catch (error) {
				console.error(error);
				toast.error(
					error instanceof Error
						? `Structure saved, but its canonical response could not be applied: ${error.message}`
						: "Structure saved, but its canonical response could not be applied."
				);
				return false;
			}
			toast.success("Control structure saved.");
			return true;
		} catch (error) {
			console.error(error);
			toast.error(
				error instanceof Error ? error.message : "Error saving control structure."
			);
			return false;
		} finally {
			setIsSaving(false);
		}
	};
	const handleToolbarSave = async () => {
		if (!canonicalReloadRequired) {
			await handleSave();
			return;
		}
		if (isSaving) return;
		setIsSaving(true);
		try {
			if (await reloadCanonicalStructure()) {
				toast.success("Saved control structure reloaded.");
			}
		} finally {
			setIsSaving(false);
		}
	};
	const handleDiscard = async (): Promise<boolean> => {
		if (isSaving) return false;
		setIsSaving(true);
		try {
			const reloaded = await reloadCanonicalStructure();
			if (reloaded) toast.success("Unsaved Canvas changes discarded.");
			return reloaded;
		} finally {
			setIsSaving(false);
		}
	};
	const handleExport = async (format: CanvasExportFormat) => {
		const svg = editor.exportSvg();
		if (!svg) {
			toast.warning("Add content to the canvas before exporting.");
			return;
		}

		try {
			await exportControlStructure(svg, format);
		} catch (error) {
			console.error(error);
			toast.error(
				error instanceof Error
					? `Could not export the control structure: ${error.message}`
					: "Could not export the control structure."
			);
		}
	};
	const handleReplaceSavedImage = async () => {
		const svg = editor.exportSvg();
		if (!svg) {
			toast.warning("Add content to the canvas before replacing the saved image.");
			return;
		}

		setIsReplacingImage(true);
		try {
			const currentImages = await getControlStructureImages(analysisId);
			const imageFile = await createControlStructureImageFile(svg);
			await saveControlStructureImage(imageFile, analysisId);
			const deletionResults = await Promise.allSettled(
				currentImages.map(image => deleteControlStructureImage(image.id))
			);
			await queryClient.invalidateQueries({
				queryKey: ["control-structure-image", analysisId]
			});
			setReplaceImageConfirmationOpen(false);

			if (deletionResults.some(result => result.status === "rejected")) {
				toast.error(
					"The new image was uploaded, but one or more previous images could not be removed."
				);
				return;
			}
			toast.success("The saved Step 2 image was replaced.");
		} catch (error) {
			console.error(error);
			toast.error(
				error instanceof Error
					? `Could not replace the saved Step 2 image: ${error.message}`
					: "Could not replace the saved Step 2 image."
			);
		} finally {
			setIsReplacingImage(false);
		}
	};
	useEffect(() => {
		onActionsReady({
			save: handleSave,
			discard: handleDiscard,
			export: handleExport,
			requestImageReplacement: () => setReplaceImageConfirmationOpen(true)
		});
	}, [onActionsReady, handleSave, handleDiscard, handleExport]);

	return (
		<div className={styles.editor}>
			<ComponentPalette
				environmentIncluded={editor.environmentIncluded}
				onAddComponent={(type: IComponentType) => editor.onAddComponent(type)}
			/>

			<section className={styles.canvas_section} aria-label="Control structure diagram editor">
				<CanvasToolbar
					zoom={editor.zoom}
					hasSelection={editor.hasSelection}
					onReset={editor.resetView}
					onZoomOut={editor.zoomOut}
					onZoomIn={editor.zoomIn}
					onDelete={editor.deleteSelected}
					onClear={() => setClearConfirmationOpen(true)}
					onSave={handleToolbarSave}
					isSaving={isSaving}
					saveLabel={
						canonicalReloadRequired ? "Reload saved structure" : "Save"
					}
				/>
				{canonicalReloadRequired && (
					<p role="alert">
						The structure was saved, but its canonical data could not be loaded.
						Reload it before saving again.
					</p>
				)}
				{loadError && isActive && (
					<p role="alert">
						Could not refresh control structure: {loadError.message}
					</p>
				)}
				<div
					ref={editor.canvasContainerRef}
					className={styles.canvas}
					role="application"
					aria-label="Control structure canvas. Use the component palette to add nodes."
					tabIndex={0}
				/>
				<p className={styles.canvas_hint}>
					Select a component or connection to edit its properties. Drag the background to pan;
					use the wheel to zoom.
				</p>
			</section>

			<PropertiesPanel
				draft={editor.draft}
				validationMessage={editor.validationMessage}
				fatherOptions={editor.fatherOptions}
				allowedInteractionTypes={editor.allowedInteractionTypes}
				onComponentChange={editor.onComponentChange}
				onConnectionChange={editor.onConnectionChange}
				onInteractionNameChange={editor.onInteractionNameChange}
				onInteractionTypeChange={editor.onInteractionTypeChange}
				onInteractionRemove={editor.onInteractionRemove}
				onInteractionAdd={editor.onInteractionAdd}
				onApply={editor.applyDraft}
			/>
			<ModalConfirm
				open={replaceImageConfirmationOpen}
				onClose={() => {
					if (!isReplacingImage) setReplaceImageConfirmationOpen(false);
				}}
				onConfirm={handleReplaceSavedImage}
				isLoading={isReplacingImage}
				message="The image currently stored for this analysis in Step 2 will be replaced with a PNG of the current canvas. Continue?"
				title="Replace saved Step 2 image"
				btnText="Replace"
			/>
			<ModalConfirm
				open={clearConfirmationOpen}
				onClose={() => setClearConfirmationOpen(false)}
				onConfirm={clearDiagram}
				message="Do you want to clear all components and connections?"
				title="Clear Diagram"
				btnText="Clear"
			/>
		</div>
	);
}

export default VisualControlStructure;
