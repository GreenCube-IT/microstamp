import AnalysisHeader from "@components/AnalysisHeader";
import Button from "@components/Button";
import { ModalPDFPreview } from "@components/Modal";
import { ModalButtons, ModalContainer, ModalHeader } from "@components/Modal/Templates";
import PageActions from "@components/PageActions";
import { getStep2PDF } from "@http/Export";
import { IAnalysisReadDto } from "@interfaces/IAnalysis";
import { ISteps } from "@interfaces/ISteps";
import { useCallback, useRef, useState } from "react";
import { BiExport as PdfIcon } from "react-icons/bi";
import { toast } from "sonner";
import { useOutletContext } from "react-router-dom";
import styles from "./AnalysisControlStructure.module.css";
import ComponentsContainer from "./ComponentsContainer";
import ConnectionsContainer from "./ConnectionsContainer";
import ControlStructureImage from "./ControlStructureImage";
import VisualControlStructure from "./VisualControlStructure";
import type { VisualControlStructureActions } from "./VisualControlStructure";
import { shouldConfirmCanvasNavigation } from "./controlStructureMode";

function AnalysisControlStructure() {
	/* - - - - - - - - - - - - - - - - - - - - - - */
	// * Handle Get Analysis

	const analysis: IAnalysisReadDto = useOutletContext();
	const [mode, setMode] = useState<"forms" | "visual">("forms");
	const [visualEditorStarted, setVisualEditorStarted] = useState(false);
	const [environmentIncluded, setEnvironmentIncluded] = useState(false);
	const [canvasDirty, setCanvasDirty] = useState(false);
	const [pendingModeChange, setPendingModeChange] = useState(false);
	const [pendingAction, setPendingAction] = useState<"save" | "discard" | null>(null);
	const canvasActionsRef = useRef<VisualControlStructureActions | null>(null);
	const registerCanvasActions = useCallback((actions: VisualControlStructureActions) => {
		canvasActionsRef.current = actions;
	}, []);
	const handleModeChange = (nextMode: "forms" | "visual") => {
		if (shouldConfirmCanvasNavigation(mode, nextMode, canvasDirty)) {
			setPendingModeChange(true);
			return;
		}
		setMode(nextMode);
		if (nextMode === "visual") setVisualEditorStarted(true);
	};
	const completeModeChange = () => {
		setPendingModeChange(false);
		setPendingAction(null);
		setMode("forms");
	};
	const handleSaveAndChangeMode = async () => {
		const save = canvasActionsRef.current?.save;
		if (!save || pendingAction) return;
		setPendingAction("save");
		try {
			if (await save()) completeModeChange();
		} catch (error) {
			toast.error(error instanceof Error ? error.message : "Could not save Canvas changes.");
		} finally {
			setPendingAction(null);
		}
	};
	const handleDiscardAndChangeMode = async () => {
		const discard = canvasActionsRef.current?.discard;
		if (!discard || pendingAction) return;
		setPendingAction("discard");
		try {
			if (await discard()) completeModeChange();
		} catch (error) {
			toast.error(error instanceof Error ? error.message : "Could not discard Canvas changes.");
		} finally {
			setPendingAction(null);
		}
	};
	const cancelModeChange = () => {
		if (pendingAction) return;
		setPendingModeChange(false);
	};

	/* - - - - - - - - - - - - - - - - - - - - - - */
	// * Handle Get Step 2 PDF

	const [modalStep2PdfOpen, setModalStep2PdfOpen] = useState(false);
	const toggleModalStep2Pdf = () => setModalStep2PdfOpen(!modalStep2PdfOpen);

	/* - - - - - - - - - - - - - - - - - - - - - - */

	return (
		<>
			<AnalysisHeader
				analysis={analysis}
				step={ISteps.STEP_2}
				controlStructureMode={mode}
				onChangeControlStructureMode={handleModeChange}
			/>

			{mode === "forms" && (
				<>
					<ComponentsContainer analysisId={analysis.id} />
					<ConnectionsContainer analysisId={analysis.id} />
					<ControlStructureImage analysisId={analysis.id} />

					<PageActions>
						<Button variant="dark" icon={PdfIcon} onClick={toggleModalStep2Pdf}>
							Export Step 2
						</Button>
						<ModalPDFPreview
							open={modalStep2PdfOpen}
							onClose={toggleModalStep2Pdf}
							fetchPDF={getStep2PDF}
							analysisId={analysis.id}
							title={"Export Step 2"}
						/>
					</PageActions>
				</>
			)}
			<main
				className={`${styles.workspace} ${
					mode === "visual" ? "" : styles.workspace_hidden
				}`}
				aria-labelledby="visual-workspace-title"
				aria-hidden={mode !== "visual"}
			>
				<div className={styles.workspace_header}>
					<h1 id="visual-workspace-title">Visual control structure</h1>
					<p>Model components and their control or feedback interactions.</p>
				</div>
				{visualEditorStarted && (
					<VisualControlStructure
						analysisId={analysis.id}
						isActive={mode === "visual"}
						isDirty={canvasDirty}
						onDirtyChange={setCanvasDirty}
						environmentIncluded={environmentIncluded}
						onEnvironmentIncludedChange={setEnvironmentIncluded}
						onActionsReady={registerCanvasActions}
					/>
				)}
			</main>
			<ModalContainer open={pendingModeChange} size="normal">
				<ModalHeader
					title="Unsaved Canvas changes"
					onClose={cancelModeChange}
				/>
				<p className={styles.pending_changes_message}>
					The Canvas has changes that have not been saved. Save them before
					switching to Forms, discard them, or stay in the Canvas.
				</p>
				<ModalButtons>
					<Button
						variant="dark"
						size="small"
						onClick={cancelModeChange}
						disabled={pendingAction !== null}
					>
						Cancel
					</Button>
					<Button
						variant="dark"
						size="small"
						onClick={handleDiscardAndChangeMode}
						isLoading={pendingAction === "discard"}
						disabled={pendingAction !== null && pendingAction !== "discard"}
					>
						Discard
					</Button>
					<Button
						size="small"
						onClick={handleSaveAndChangeMode}
						isLoading={pendingAction === "save"}
						disabled={pendingAction !== null && pendingAction !== "save"}
					>
						Save
					</Button>
				</ModalButtons>
			</ModalContainer>
		</>
	);
}

export default AnalysisControlStructure;
